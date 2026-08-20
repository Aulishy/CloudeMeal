package com.cm.order.listener;

import com.alibaba.fastjson.JSON;
import com.cm.dto.StockDeductResultMessage;
import com.cm.order.config.RabbitMQConfig;
import com.cm.order.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Slf4j
public class StockDeductResultListener {

    @Autowired
    private OrderService orderService;

    @RabbitListener(queues = RabbitMQConfig.STOCK_DEDUCT_RESULT_QUEUE)
    public void receiveStockDeductResult(Map<String, Object> payload) {
        StockDeductResultMessage message = JSON.parseObject(JSON.toJSONString(payload), StockDeductResultMessage.class);
        log.info("Received stock deduction result, message={}", message);
        orderService.handleStockDeductResult(message);
    }
}
