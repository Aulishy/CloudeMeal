package com.cm.order.config;

import com.cm.order.service.OrderOutboxService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;

@Configuration
@Slf4j
public class RabbitTemplateConfig {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private CachingConnectionFactory cachingConnectionFactory;

    @Autowired
    private OrderOutboxService orderOutboxService;

    @PostConstruct
    public void initRabbitTemplate() {
        cachingConnectionFactory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.CORRELATED);
        cachingConnectionFactory.setPublisherReturns(true);

        rabbitTemplate.setMandatory(true);
        rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            orderOutboxService.handlePublisherConfirm(correlationData, ack, cause);
            if (ack) {
                log.debug("MQ message confirmed by broker, correlationData={}", correlationData);
                return;
            }
            log.error("MQ message failed to reach broker, correlationData={}, cause={}", correlationData, cause);
        });
        rabbitTemplate.setReturnsCallback(returned -> {
            orderOutboxService.handleReturnedMessage(returned);
            log.error(
                    "MQ message routed back, exchange={}, routingKey={}, replyCode={}, replyText={}, body={}",
                    returned.getExchange(),
                    returned.getRoutingKey(),
                    returned.getReplyCode(),
                    returned.getReplyText(),
                    new String(returned.getMessage().getBody(), StandardCharsets.UTF_8)
            );
        });
    }
}
