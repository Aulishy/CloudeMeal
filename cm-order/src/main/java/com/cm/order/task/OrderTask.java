package com.cm.order.task;

import com.cm.entity.Orders;
import com.cm.order.mapper.OrderMapper;
import com.cm.order.service.OrderService;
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
    @Autowired
    private OrderService orderService;

    @Scheduled(cron = "0 * * * * ?")
    public void processTimeOutOrder() {
        log.info("Process payment timeout orders");
        List<Orders> stockLockingOrders = orderMapper.getByStatusAndOrderTimeGT(
                Orders.STOCK_LOCKING,
                LocalDateTime.now().plusMinutes(-5)
        );
        if (stockLockingOrders != null && !stockLockingOrders.isEmpty()) {
            for (Orders order : stockLockingOrders) {
                int updatedRows = orderMapper.cancelIfCurrentStatus(
                        order.getId(),
                        Orders.STOCK_LOCKING,
                        "stock lock timeout, auto cancelled",
                        LocalDateTime.now()
                );
                if (updatedRows > 0) {
                    orderService.releaseOrderStock(order.getId());
                }
            }
        }

        List<Orders> ordersList = orderMapper.getByStatusAndOrderTimeGT(
                Orders.PENDING_PAYMENT,
                LocalDateTime.now().plusMinutes(-15)
        );
        if (ordersList == null || ordersList.isEmpty()) {
            return;
        }

        for (Orders order : ordersList) {
            int updatedRows = orderMapper.cancelIfCurrentStatus(
                    order.getId(),
                    Orders.PENDING_PAYMENT,
                    "order timeout, auto cancelled",
                    LocalDateTime.now()
            );
            if (updatedRows > 0) {
                orderService.releaseOrderStock(order.getId());
            }
        }
    }

    @Scheduled(cron = "0 0 1 * * ?")
    public void processDeliveryTimeOutOrder() {
        log.info("Process delivery timeout orders");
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
