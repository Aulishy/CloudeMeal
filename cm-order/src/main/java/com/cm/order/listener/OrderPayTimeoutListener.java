package com.cm.order.listener;

import com.cm.entity.Orders;
import com.cm.order.config.RabbitMQConfig;
import com.cm.order.mapper.OrderMapper;
import com.cm.order.service.OrderService;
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
    @Autowired
    private OrderService orderService;

    @RabbitListener(queues = RabbitMQConfig.ORDER_CANCEL_QUEUE)
    public void receiveOrderTimeoutMessage(Long orderId) {
        log.info("接收到订单超时未支付消息，准备校验订单状态，订单ID: {}", orderId);
        if (orderId == null) {
            return;
        }

        Orders order = orderMapper.getById(orderId);
        if (order == null || !Orders.PENDING_PAYMENT.equals(order.getStatus())) {
            return;
        }

        int updatedRows = orderMapper.cancelIfCurrentStatus(
                orderId,
                Orders.PENDING_PAYMENT,
                "订单超时未支付，系统自动取消",
                LocalDateTime.now()
        );
        if (updatedRows > 0) {
            orderService.releaseOrderStock(orderId);
            log.info("订单 {} 确认超时未支付，执行自动取消", orderId);
        }
    }
}
