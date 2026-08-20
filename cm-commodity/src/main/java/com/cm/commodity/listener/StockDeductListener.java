package com.cm.commodity.listener;

import com.alibaba.fastjson.JSON;
import com.cm.commodity.config.RabbitMQConfig;
import com.cm.commodity.service.DishService;
import com.cm.dto.StockDeductMessage;
import com.cm.dto.StockDeductResultMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Slf4j
public class StockDeductListener {

    @Autowired
    private DishService dishService;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @RabbitListener(queues = RabbitMQConfig.STOCK_DEDUCT_QUEUE)
    public void receiveStockDeductMessage(Map<String, Object> payload) {
        StockDeductMessage message = JSON.parseObject(JSON.toJSONString(payload), StockDeductMessage.class);
        Long orderId = message == null ? null : message.getOrderId();
        if (message == null) {
            sendResult(orderId, false, "stock deduct message is empty");
            return;
        }
        try {
            dishService.reserveStock(orderId, message.getItems());
            sendResult(orderId, true, "stock reserved");
        } catch (Exception ex) {
            log.error("Stock deduction failed, orderId={}", orderId, ex);
            sendResult(orderId, false, ex.getMessage());
        }
    }

    private void sendResult(Long orderId, boolean success, String resultMessage) {
        StockDeductResultMessage result = StockDeductResultMessage.builder()
                .orderId(orderId)
                .success(success)
                .message(resultMessage)
                .build();
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.STOCK_EXCHANGE,
                success ? RabbitMQConfig.STOCK_DEDUCT_SUCCESS_ROUTING_KEY : RabbitMQConfig.STOCK_DEDUCT_FAILED_ROUTING_KEY,
                result
        );
    }
}
