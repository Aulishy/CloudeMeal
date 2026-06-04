package com.cm.order.listener;

import com.cm.order.config.RabbitMQConfig;
import com.cm.entity.Orders;
import com.cm.order.mapper.OrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@Slf4j
public class OrderPayTimeoutListener {

    @Autowired
    private OrderMapper orderMapper;

    /**
     * 监听死信队列，处理15分钟未支付的订单
     */
    @RabbitListener(queues = RabbitMQConfig.ORDER_CANCEL_QUEUE)
    public void receiveOrderTimeoutMessage(Long orderId) {
        log.info("接收到订单超时未支付消息，准备校验订单状态，订单ID: {}", orderId);
        if (orderId == null) {
            return;
        }

        Orders orderDB = orderMapper.getById(orderId);
        // 如果订单存在，并且状态仍然为“待付款” (1)，则执行自动取消
        if (orderDB != null && orderDB.getStatus().equals(Orders.PENDING_PAYMENT)) {
            log.info("订单 {} 确认超时未支付，执行自动取消", orderId);
            // 更新取消时间、订单状态、取消原因
            orderMapper.cancel(LocalDateTime.now(), orderId, "订单超时未支付，系统自动取消");
        }
    }
}