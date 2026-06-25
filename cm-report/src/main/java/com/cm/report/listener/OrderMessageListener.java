package com.cm.report.listener;

import com.cm.report.service.SalesRankingRedisService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class OrderMessageListener {

    @Autowired
    private SalesRankingRedisService salesRankingRedisService;

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = "report.order.completed.queue"),
            exchange = @Exchange(name = "order.exchange", type = ExchangeTypes.DIRECT),
            key = "order.completed"
    ))
    public void handleOrderCompleted(List<Map<String, Object>> details) {
        log.info("Report service received completed order message: {}", details);
        try {
            salesRankingRedisService.incrementSales(LocalDate.now(), details);
            log.info("Completed order sales ranking update succeeded");
        } catch (Exception e) {
            log.error("Completed order sales ranking update failed", e);
            throw new IllegalStateException("Failed to process completed order message", e);
        }
    }

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = "report.order.cancelled.queue"),
            exchange = @Exchange(name = "order.exchange", type = ExchangeTypes.DIRECT),
            key = "order.cancelled"
    ))
    public void handleOrderCancelled(List<Map<String, Object>> details) {
        log.info("Report service received cancelled order message: {}", details);
        try {
            salesRankingRedisService.decrementSales(LocalDate.now(), details);
            log.info("Cancelled order sales ranking update succeeded");
        } catch (Exception e) {
            log.error("Cancelled order sales ranking update failed", e);
            throw new IllegalStateException("Failed to process cancelled order message", e);
        }
    }
}