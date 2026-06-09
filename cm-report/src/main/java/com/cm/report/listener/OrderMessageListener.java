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

    /**
     * 监听订单完成消息，增加销量排行榜
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = "report.order.completed.queue"), // 报表服务专用的完成队列
            exchange = @Exchange(name = "order.exchange", type = ExchangeTypes.DIRECT), // 监听订单交换机
            key = "order.completed" // 路由键匹配
    ))
    public void handleOrderCompleted(List<Map<String, Object>> details) {
        log.info("【报表微服务】收到订单完成消息，准备增加销量: {}", details);
        try {
            salesRankingRedisService.incrementSales(LocalDate.now(), details);
            log.info("【报表微服务】销量增加成功！");
        } catch (Exception e) {
            log.error("【报表微服务】销量增加失败", e);
        }
    }

    /**
     * 监听订单取消消息，扣减销量排行榜 (针对退单场景)
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = "report.order.cancelled.queue"), // 报表服务专用的取消队列
            exchange = @Exchange(name = "order.exchange", type = ExchangeTypes.DIRECT),
            key = "order.cancelled"
    ))
    public void handleOrderCancelled(List<Map<String, Object>> details) {
        log.info("【报表微服务】收到订单取消消息，准备扣减销量: {}", details);
        try {
            salesRankingRedisService.decrementSales(LocalDate.now(), details);
            log.info("【报表微服务】销量扣减成功！");
        } catch (Exception e) {
            log.error("【报表微服务】销量扣减失败", e);
        }
    }
}