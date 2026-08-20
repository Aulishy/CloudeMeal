package com.cm.commodity.listener;

import com.alibaba.fastjson.JSON;
import com.cm.commodity.config.RabbitMQConfig;
import com.cm.commodity.service.DishService;
import com.cm.dto.StockReleaseMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Slf4j
public class StockReleaseListener {

    @Autowired
    private DishService dishService;

    @RabbitListener(queues = RabbitMQConfig.STOCK_RELEASE_QUEUE)
    public void receiveStockReleaseMessage(Map<String, Object> payload) {
        StockReleaseMessage message = JSON.parseObject(JSON.toJSONString(payload), StockReleaseMessage.class);
        Long orderId = message == null ? null : message.getOrderId();
        if (message == null) {
            log.warn("Stock release message is empty");
            return;
        }
        dishService.releaseReservedStock(orderId);
    }
}
