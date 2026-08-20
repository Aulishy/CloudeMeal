package com.cm.order.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.cm.entity.OrderOutboxMessage;
import com.cm.order.mapper.OrderOutboxMessageMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class OrderOutboxService {

    private static final int MAX_RETRY_COUNT = 5;
    private static final int BATCH_SIZE = 50;
    private static final int RETRY_DELAY_SECONDS = 30;
    private static final int SENDING_TIMEOUT_SECONDS = 60;
    private static final int DEFAULT_QUERY_LIMIT = 100;

    @Autowired
    private OrderOutboxMessageMapper orderOutboxMessageMapper;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    public void saveDelayOrderCancelMessage(String exchangeName, String routingKey, Long orderId) {
        saveMessage(exchangeName, routingKey, JSON.toJSONString(orderId), OrderOutboxMessage.PAYLOAD_TYPE_LONG);
    }

    public void saveJsonMessage(String exchangeName, String routingKey, List<Map<String, Object>> payload) {
        saveMessage(exchangeName, routingKey, JSON.toJSONString(payload), OrderOutboxMessage.PAYLOAD_TYPE_JSON);
    }

    public void saveObjectMessage(String exchangeName, String routingKey, Object payload) {
        saveMessage(exchangeName, routingKey, JSON.toJSONString(payload), OrderOutboxMessage.PAYLOAD_TYPE_OBJECT);
    }

    @Scheduled(fixedDelay = 10000, initialDelay = 10000)
    public void dispatchReadyMessages() {
        LocalDateTime now = LocalDateTime.now();
        orderOutboxMessageMapper.recoverStuckSendingMessages(
                now.minusSeconds(SENDING_TIMEOUT_SECONDS),
                MAX_RETRY_COUNT,
                now.plusSeconds(RETRY_DELAY_SECONDS),
                "Outbox message confirmation timeout",
                now
        );

        List<OrderOutboxMessage> readyMessages = orderOutboxMessageMapper.listReadyMessages(now, BATCH_SIZE);
        if (readyMessages == null || readyMessages.isEmpty()) {
            return;
        }

        for (OrderOutboxMessage readyMessage : readyMessages) {
            dispatchMessage(readyMessage.getId());
        }
    }

    public void handlePublisherConfirm(CorrelationData correlationData, boolean ack, String cause) {
        Long messageId = parseMessageId(correlationData == null ? null : correlationData.getId());
        if (messageId == null) {
            log.warn("Received publisher confirm without valid correlation data");
            return;
        }

        if (ack) {
            orderOutboxMessageMapper.markSent(messageId, LocalDateTime.now(), LocalDateTime.now());
            return;
        }

        log.error("Outbox message {} was nacked by broker, cause={}", messageId, cause);
        orderOutboxMessageMapper.markFailed(
                messageId,
                MAX_RETRY_COUNT,
                LocalDateTime.now().plusSeconds(RETRY_DELAY_SECONDS),
                truncateError(cause),
                LocalDateTime.now()
        );
    }

    public void handleReturnedMessage(ReturnedMessage returnedMessage) {
        Message message = returnedMessage.getMessage();
        Long messageId = parseMessageId(message == null ? null : message.getMessageProperties().getMessageId());
        if (messageId == null) {
            log.warn("Received returned message without message id");
            return;
        }

        String error = "Returned by exchange=" + returnedMessage.getExchange()
                + ", routingKey=" + returnedMessage.getRoutingKey()
                + ", replyCode=" + returnedMessage.getReplyCode()
                + ", replyText=" + returnedMessage.getReplyText();
        log.error("Outbox message {} was returned: {}", messageId, error);
        orderOutboxMessageMapper.markFailed(
                messageId,
                MAX_RETRY_COUNT,
                LocalDateTime.now().plusSeconds(RETRY_DELAY_SECONDS),
                truncateError(error),
                LocalDateTime.now()
        );
    }

    public List<OrderOutboxMessage> listMessagesByStatus(Integer status, Integer limit) {
        Integer queryLimit = normalizeLimit(limit);
        return orderOutboxMessageMapper.listByStatus(status, queryLimit);
    }

    public void retryMessage(Long id) {
        OrderOutboxMessage message = orderOutboxMessageMapper.getById(id);
        if (message == null) {
            throw new IllegalArgumentException("Outbox message does not exist: " + id);
        }
        if (message.getStatus() == null
                || (message.getStatus() != OrderOutboxMessage.STATUS_RETRY
                && message.getStatus() != OrderOutboxMessage.STATUS_DEAD)) {
            throw new IllegalStateException("Only retry or dead messages can be retried manually");
        }

        LocalDateTime now = LocalDateTime.now();
        int updated = orderOutboxMessageMapper.resetToPending(id, now, now);
        if (updated == 0) {
            throw new IllegalStateException("Failed to claim outbox message for retry");
        }
        dispatchMessage(id);
    }

    private void saveMessage(String exchangeName, String routingKey, String payload, String payloadType) {
        LocalDateTime now = LocalDateTime.now();
        OrderOutboxMessage message = OrderOutboxMessage.builder()
                .exchangeName(exchangeName)
                .routingKey(routingKey)
                .payload(payload)
                .payloadType(payloadType)
                .status(OrderOutboxMessage.STATUS_PENDING)
                .retryCount(0)
                .maxRetryCount(MAX_RETRY_COUNT)
                .nextRetryTime(now)
                .createTime(now)
                .updateTime(now)
                .build();
        orderOutboxMessageMapper.insert(message);

        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchMessage(message.getId());
                }
            });
            return;
        }

        dispatchMessage(message.getId());
    }

    private void dispatchMessage(Long messageId) {
        OrderOutboxMessage message = orderOutboxMessageMapper.getById(messageId);
        if (message == null) {
            return;
        }
        if (message.getStatus() == null
                || (message.getStatus() != OrderOutboxMessage.STATUS_PENDING
                && message.getStatus() != OrderOutboxMessage.STATUS_RETRY)) {
            return;
        }

        int claimed = orderOutboxMessageMapper.markSending(messageId, LocalDateTime.now());
        if (claimed == 0) {
            return;
        }

        try {
            rabbitTemplate.convertAndSend(
                    message.getExchangeName(),
                    message.getRoutingKey(),
                    parsePayload(message),
                    rabbitMessage -> {
                        rabbitMessage.getMessageProperties().setMessageId(String.valueOf(message.getId()));
                        return rabbitMessage;
                    },
                    new CorrelationData(String.valueOf(message.getId()))
            );
        } catch (Exception ex) {
            log.error("Failed to publish outbox message {}", messageId, ex);
            orderOutboxMessageMapper.markFailed(
                    messageId,
                    MAX_RETRY_COUNT,
                    LocalDateTime.now().plusSeconds(RETRY_DELAY_SECONDS),
                    truncateError(ex.getMessage()),
                    LocalDateTime.now()
            );
        }
    }

    private Object parsePayload(OrderOutboxMessage message) {
        if (OrderOutboxMessage.PAYLOAD_TYPE_LONG.equals(message.getPayloadType())) {
            return JSON.parseObject(message.getPayload(), Long.class);
        }
        if (OrderOutboxMessage.PAYLOAD_TYPE_JSON.equals(message.getPayloadType())) {
            return JSON.parseObject(message.getPayload(), new TypeReference<List<Map<String, Object>>>() {
            });
        }
        if (OrderOutboxMessage.PAYLOAD_TYPE_OBJECT.equals(message.getPayloadType())) {
            return JSON.parseObject(message.getPayload(), new TypeReference<Map<String, Object>>() {
            });
        }
        throw new IllegalArgumentException("Unsupported outbox payload type: " + message.getPayloadType());
    }

    private Long parseMessageId(String messageId) {
        if (messageId == null || messageId.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(messageId);
        } catch (NumberFormatException ex) {
            log.warn("Invalid outbox message id: {}", messageId);
            return null;
        }
    }

    private String truncateError(String errorMessage) {
        if (errorMessage == null || errorMessage.length() <= 500) {
            return errorMessage;
        }
        return errorMessage.substring(0, 500);
    }

    private Integer normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_QUERY_LIMIT;
        }
        return Math.min(limit, 200);
    }
}
