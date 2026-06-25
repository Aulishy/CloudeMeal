package com.cm.order.task;

import com.cm.entity.Orders;
import com.cm.order.mapper.OrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@Slf4j
public class OrderTask {
    @Autowired
    private OrderMapper orderMapper;

    @Scheduled(cron = "0 * * * * ?")
    public void processTimeOutOrder() {
        log.info("定时处理超时订单");
        List<Orders> ordersList = orderMapper.getByStatusAndOrderTimeGT(
                Orders.PENDING_PAYMENT,
                LocalDateTime.now().plusMinutes(-15)
        );
        if (ordersList == null || ordersList.isEmpty()) {
            return;
        }

        for (Orders order : ordersList) {
            orderMapper.cancelIfCurrentStatus(
                    order.getId(),
                    Orders.PENDING_PAYMENT,
                    "订单超时，自动取消",
                    LocalDateTime.now()
            );
        }
    }

    @Scheduled(cron = "0 0 1 * * ?")
    public void processDeliveryTimeOutOrder() {
        log.info("定时处理处于派送中的订单");
        List<Orders> ordersList = orderMapper.getByStatusAndOrderTimeGT(
                Orders.DELIVERY_IN_PROGRESS,
                LocalDateTime.now().plusMinutes(-60)
        );
        if (ordersList == null || ordersList.isEmpty()) {
            return;
        }

        for (Orders order : ordersList) {
            orderMapper.updateStatusIfCurrent(
                    order.getId(),
                    Orders.COMPLETED,
                    Orders.DELIVERY_IN_PROGRESS
            );
        }
    }
}
