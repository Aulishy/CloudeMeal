package com.cm.order.service.impl;

import com.alibaba.fastjson.JSON;
import com.cm.constant.MessageConstant;
import com.cm.context.BaseContext;
import com.cm.dto.OrdersCancelDTO;
import com.cm.dto.OrdersConfirmDTO;
import com.cm.dto.OrdersPageQueryDTO;
import com.cm.dto.OrdersRejectionDTO;
import com.cm.dto.OrdersSubmitDTO;
import com.cm.dto.StockDeductMessage;
import com.cm.dto.StockDeductResultMessage;
import com.cm.dto.StockDeductionDTO;
import com.cm.dto.StockReleaseMessage;
import com.cm.entity.AddressBook;
import com.cm.entity.OrderDetail;
import com.cm.entity.Orders;
import com.cm.entity.ShoppingCart;
import com.cm.exception.AddressBookBusinessException;
import com.cm.exception.OrderBusinessException;
import com.cm.order.client.UserClient;
import com.cm.order.config.RabbitMQConfig;
import com.cm.order.mapper.OrderDetailMapper;
import com.cm.order.mapper.OrderMapper;
import com.cm.order.mapper.ShoppingCartMapper;
import com.cm.order.service.OrderOutboxService;
import com.cm.order.service.OrderService;
import com.cm.order.websocket.WebSocketServer;
import com.cm.result.PageResult;
import com.cm.utils.OrderNumberUtil;
import com.cm.vo.OrderStatisticsVO;
import com.cm.vo.OrderSubmitVO;
import com.cm.vo.OrderVO;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestBody;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@Slf4j
public class OrderServiceImpl implements OrderService {
    @Autowired
    private UserClient userClient;
    @Autowired
    private OrderDetailMapper orderDetailMapper;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private ShoppingCartMapper shoppingCartMapper;
    @Autowired
    private WebSocketServer webSocketServer;
    @Autowired
    private RedissonClient redissonClient;
    @Autowired
    private OrderOutboxService orderOutboxService;

    @Override
    @Transactional
    public OrderSubmitVO submitOrder(@RequestBody OrdersSubmitDTO ordersSubmitDTO) {
        Long userId = BaseContext.getCurrentId();
        String lockKey = "lock:order:submit:" + userId;
        RLock lock = redissonClient.getLock(lockKey);
        try {
            if (!lock.tryLock(0, 5, TimeUnit.SECONDS)) {
                throw new OrderBusinessException("您操作太快了，请稍后再试");
            }


            AddressBook addressBook = userClient.getAddressBookById(ordersSubmitDTO.getAddressBookId()).getData();
            log.info("Feign查询地址返回: addressBookId={}, result={}", ordersSubmitDTO.getAddressBookId(), addressBook);
                     if (addressBook == null) {
                throw new AddressBookBusinessException(MessageConstant.ADDRESS_BOOK_IS_NULL);
            }

            ShoppingCart shoppingCartQuery = new ShoppingCart();
            shoppingCartQuery.setUserId(userId);
            List<ShoppingCart> shoppingCartList = shoppingCartMapper.list(shoppingCartQuery);
            if (shoppingCartList == null || shoppingCartList.isEmpty()) {
                throw new AddressBookBusinessException(MessageConstant.SHOPPING_CART_IS_NULL);
            }
            List<StockDeductionDTO> stockDeductionList = buildStockDeductionList(shoppingCartList);

            Orders orders = new Orders();
            BeanUtils.copyProperties(ordersSubmitDTO, orders);
            orders.setUserId(userId);
            orders.setNumber(OrderNumberUtil.generateOrderNumber());
            orders.setOrderTime(LocalDateTime.now());
            orders.setPayStatus(Orders.UN_PAID);
            orders.setStatus(Orders.STOCK_LOCKING);
            orders.setUserName(userClient.getUserNameById(userId).getData());
            orders.setPhone(addressBook.getPhone());
            orders.setAddress(addressBook.getDetail());
            orders.setConsignee(addressBook.getConsignee());
            orderMapper.insert(orders);

            List<OrderDetail> orderDetailList = new ArrayList<>();
            for (ShoppingCart cart : shoppingCartList) {
                OrderDetail orderDetail = new OrderDetail();
                BeanUtils.copyProperties(cart, orderDetail);
                orderDetail.setOrderId(orders.getId());
                orderDetailList.add(orderDetail);
            }
            orderDetailMapper.insertBatch(orderDetailList);
            shoppingCartMapper.deleteByUserId(userId);

            StockDeductMessage stockDeductMessage = StockDeductMessage.builder()
                    .orderId(orders.getId())
                    .userId(userId)
                    .items(stockDeductionList)
                    .build();
            orderOutboxService.saveObjectMessage(
                    RabbitMQConfig.STOCK_EXCHANGE,
                    RabbitMQConfig.STOCK_DEDUCT_ROUTING_KEY,
                    stockDeductMessage
            );

            return OrderSubmitVO.builder()
                    .id(orders.getId())
                    .orderNumber(orders.getNumber())
                    .orderAmount(orders.getAmount())
                    .orderTime(orders.getOrderTime())
                    .build();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OrderBusinessException("系统繁忙，请稍后再试");
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Override
    public PageResult pageQuery(OrdersPageQueryDTO ordersPageQueryDTO) {
        PageHelper.startPage(ordersPageQueryDTO.getPage(), ordersPageQueryDTO.getPageSize());
        Long userId = BaseContext.getCurrentId();
        ordersPageQueryDTO.setUserId(userId);
        Page<Orders> page = orderMapper.pageQuery(ordersPageQueryDTO);

        List<OrderVO> list = new ArrayList<>();
        if (page != null && page.getTotal() > 0) {
            List<Long> orderIds = page.getResult().stream().map(Orders::getId).collect(Collectors.toList());
            List<OrderDetail> allDetails = orderDetailMapper.getByOrderIds(orderIds);
            Map<Long, List<OrderDetail>> detailMap = allDetails.stream().collect(Collectors.groupingBy(OrderDetail::getOrderId));

            for (Orders order : page) {
                OrderVO orderVO = new OrderVO();
                BeanUtils.copyProperties(order, orderVO);
                orderVO.setOrderDetailList(detailMap.getOrDefault(order.getId(), new ArrayList<>()));
                list.add(orderVO);
            }
        }

        return new PageResult(page.getTotal(), list);
    }

    @Override
    public OrderVO orderDetail(Long id) {
        List<OrderDetail> orderDetailList = orderDetailMapper.getById(id);
        OrderVO orderVO = new OrderVO();
        orderVO.setOrderDetailList(orderDetailList);
        Orders orders = orderMapper.getById(id);
        BeanUtils.copyProperties(orders, orderVO);
        return orderVO;
    }

    @Override
    @Transactional
    public void cancel(Long id) {
        Orders order = orderMapper.getById(id);
        ensureOrderExists(order);

        LocalDateTime cancelTime = LocalDateTime.now();
        int updatedRows = 0;
        if (Orders.STOCK_LOCKING.equals(order.getStatus())) {
            updatedRows = orderMapper.cancelIfCurrentStatus(id, Orders.STOCK_LOCKING, "user cancelled order", cancelTime);
        } else if (Orders.PENDING_PAYMENT.equals(order.getStatus())) {
            updatedRows = orderMapper.cancelIfCurrentStatus(id, Orders.PENDING_PAYMENT, "用户取消订单", cancelTime);
        } else if (Orders.TO_BE_CONFIRMED.equals(order.getStatus())) {
            updatedRows = orderMapper.cancelIfCurrentStatus(id, Orders.TO_BE_CONFIRMED, "用户取消订单", cancelTime);
        }
        ensureStatusUpdated(updatedRows);
        releaseOrderStock(id);
    }

    @Override
    public void AgainOrder(Long id) {
        Long userId = BaseContext.getCurrentId();
        List<OrderDetail> orderDetailList = orderDetailMapper.getById(id);
        List<ShoppingCart> shoppingCartList = orderDetailList.stream().map(detail -> {
            ShoppingCart shoppingCart = new ShoppingCart();
            BeanUtils.copyProperties(detail, shoppingCart, "id");
            shoppingCart.setUserId(userId);
            shoppingCart.setCreateTime(LocalDateTime.now());
            return shoppingCart;
        }).collect(Collectors.toList());
        shoppingCartMapper.insertBatch(shoppingCartList);
    }

    @Override
    public void confirm(OrdersConfirmDTO ordersConfirmDTO) {
        int updatedRows = orderMapper.updateStatusIfCurrent(
                ordersConfirmDTO.getId(),
                Orders.CONFIRMED,
                Orders.TO_BE_CONFIRMED
        );
        ensureStatusUpdated(updatedRows);
    }

    @Override
    @Transactional
    public void reject(OrdersRejectionDTO rejectionDTO) {
        Orders order = orderMapper.getById(rejectionDTO.getId());
        ensureOrderExists(order);

        int updatedRows = orderMapper.rejectIfCurrentStatus(
                rejectionDTO.getId(),
                Orders.TO_BE_CONFIRMED,
                rejectionDTO.getRejectionReason(),
                LocalDateTime.now()
        );
        ensureStatusUpdated(updatedRows);
        releaseOrderStock(rejectionDTO.getId());
    }

    @Override
    @Transactional
    public void complete(Long id) {
        int updatedRows = orderMapper.updateStatusIfCurrent(id, Orders.COMPLETED, Orders.DELIVERY_IN_PROGRESS);
        ensureStatusUpdated(updatedRows);

        List<OrderDetail> orderDetailList = orderDetailMapper.getById(id);
        if (orderDetailList != null && !orderDetailList.isEmpty()) {
            List<Map<String, Object>> detailsForMessage = buildOrderDetailMessage(orderDetailList);
            orderOutboxService.saveJsonMessage("order.exchange", "order.completed", detailsForMessage);
        }
    }

    @Override
    public OrderStatisticsVO statistics() {
        Integer toBeConfirmed = orderMapper.countByStatus(Orders.TO_BE_CONFIRMED);
        Integer confirmed = orderMapper.countByStatus(Orders.CONFIRMED);
        Integer deliveryInProgress = orderMapper.countByStatus(Orders.DELIVERY_IN_PROGRESS);
        OrderStatisticsVO orderStatisticsVO = new OrderStatisticsVO();
        orderStatisticsVO.setToBeConfirmed(toBeConfirmed);
        orderStatisticsVO.setConfirmed(confirmed);
        orderStatisticsVO.setDeliveryInProgress(deliveryInProgress);
        return orderStatisticsVO;
    }

    @Override
    @Transactional
    public void cancelOrder(OrdersCancelDTO ordersCancelDTO) {
        Orders ordersDB = orderMapper.getById(ordersCancelDTO.getId());
        ensureOrderExists(ordersDB);

        int updatedRows = orderMapper.cancelIfCurrentStatus(
                ordersCancelDTO.getId(),
                ordersDB.getStatus(),
                ordersCancelDTO.getCancelReason(),
                LocalDateTime.now()
        );
        ensureStatusUpdated(updatedRows);

        if (Orders.COMPLETED.equals(ordersDB.getStatus())) {
            List<OrderDetail> orderDetailList = orderDetailMapper.getById(ordersCancelDTO.getId());
            if (orderDetailList != null && !orderDetailList.isEmpty()) {
                List<Map<String, Object>> detailsForMessage = buildOrderDetailMessage(orderDetailList);
                orderOutboxService.saveJsonMessage("order.exchange", "order.cancelled", detailsForMessage);
            }
        } else {
            releaseOrderStock(ordersCancelDTO.getId());
        }
    }

    @Override
    public void delivery(Long id) {
        Orders ordersDB = orderMapper.getById(id);
        ensureOrderExists(ordersDB);

        int updatedRows = orderMapper.updateStatusIfCurrent(
                ordersDB.getId(),
                Orders.DELIVERY_IN_PROGRESS,
                Orders.CONFIRMED
        );
        ensureStatusUpdated(updatedRows);
    }

    @Override
    public void reminder(Long id) {
        Orders ordersDB = orderMapper.getById(id);
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        Map<String, Object> map = new HashMap<>();
        map.put("type", 2);
        map.put("orderId", id);
        map.put("content", "订单号：" + ordersDB.getNumber());
        webSocketServer.sendToAllClient(JSON.toJSONString(map));
    }

    @Override
    public List<Map<String, Object>> getAggregatedSalesByDate(LocalDate date) {
        return orderMapper.getAggregatedSalesByDate(date);
    }

    private List<Map<String, Object>> buildOrderDetailMessage(List<OrderDetail> orderDetailList) {
        return orderDetailList.stream().map(detail -> {
            Map<String, Object> map = new HashMap<>();
            map.put("name", detail.getName());
            map.put("number", detail.getNumber());
            map.put("orderId", detail.getOrderId());
            return map;
        }).collect(Collectors.toList());
    }

    private List<StockDeductionDTO> buildStockDeductionList(List<ShoppingCart> shoppingCartList) {
        return shoppingCartList.stream()
                .map(cart -> StockDeductionDTO.builder()
                        .dishId(cart.getDishId())
                        .setmealId(cart.getSetmealId())
                        .number(cart.getNumber())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public void releaseOrderStock(Long orderId) {
        orderOutboxService.saveObjectMessage(
                RabbitMQConfig.STOCK_EXCHANGE,
                RabbitMQConfig.STOCK_RELEASE_ROUTING_KEY,
                StockReleaseMessage.builder().orderId(orderId).build()
        );
    }

    @Override
    @Transactional
    public void handleStockDeductResult(StockDeductResultMessage message) {
        if (message == null || message.getOrderId() == null) {
            return;
        }
        if (Boolean.TRUE.equals(message.getSuccess())) {
            handleStockDeductSuccess(message.getOrderId());
            return;
        }
        handleStockDeductFailed(message.getOrderId(), message.getMessage());
    }

    private void handleStockDeductSuccess(Long orderId) {
        int updatedRows = orderMapper.updateStatusIfCurrent(orderId, Orders.PENDING_PAYMENT, Orders.STOCK_LOCKING);
        if (updatedRows > 0) {
            orderOutboxService.saveDelayOrderCancelMessage(
                    RabbitMQConfig.ORDER_DELAY_EXCHANGE,
                    RabbitMQConfig.ORDER_DELAY_ROUTING_KEY,
                    orderId
            );
            return;
        }

        Orders order = orderMapper.getById(orderId);
        if (order != null && Orders.CANCELLED.equals(order.getStatus())) {
            releaseOrderStock(orderId);
        }
    }

    private void handleStockDeductFailed(Long orderId, String reason) {
        orderMapper.cancelIfCurrentStatus(
                orderId,
                Orders.STOCK_LOCKING,
                reason == null || reason.isEmpty() ? "stock deduction failed" : reason,
                LocalDateTime.now()
        );
    }

    private void ensureOrderExists(Orders order) {
        if (order == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
    }

    private void ensureStatusUpdated(int updatedRows) {
        if (updatedRows == 0) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }
}
