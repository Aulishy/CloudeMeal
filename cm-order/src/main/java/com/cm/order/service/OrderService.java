package com.cm.order.service;


import com.cm.dto.*;
import com.cm.entity.OrderDetail;
import com.cm.entity.Orders;
import com.cm.result.PageResult;
import com.cm.vo.OrderStatisticsVO;
import com.cm.vo.OrderSubmitVO;
import com.cm.vo.OrderVO;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface OrderService {
    OrderSubmitVO submitOrder(OrdersSubmitDTO ordersSubmitDTO);

    PageResult pageQuery(OrdersPageQueryDTO ordersPageQueryDTO);

    OrderVO orderDetail(Long id);

    void cancel(Long id);

    void AgainOrder(Long id);

    void confirm(OrdersConfirmDTO ordersConfirmDTO);

    void reject(OrdersRejectionDTO rejectionDTO);

    void complete(Long id);

    OrderStatisticsVO statistics();

    void cancelOrder(OrdersCancelDTO ordersCancelDTO);

    void delivery(Long id);

    void reminder(Long id);

    void releaseOrderStock(Long orderId);

    void handleStockDeductResult(StockDeductResultMessage message);

    List<Map<String, Object>> getAggregatedSalesByDate(LocalDate date);
}
