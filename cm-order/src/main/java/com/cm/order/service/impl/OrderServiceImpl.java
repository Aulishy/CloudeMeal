package com.cm.order.service.impl;

import com.alibaba.fastjson.JSON;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.cm.constant.MessageConstant;
import com.cm.context.BaseContext;
import com.cm.dto.*;
import com.cm.entity.*;
import com.cm.exception.AddressBookBusinessException;
import com.cm.exception.OrderBusinessException;
import com.cm.order.mapper.*;
import com.cm.result.PageResult;
import com.cm.result.Result;
import com.cm.order.client.UserClient;
import com.cm.order.service.OrderService;
import com.cm.order.service.ShoppingCartService;
import com.cm.utils.OrderNumberUtil;
import com.cm.vo.OrderStatisticsVO;
import com.cm.vo.OrderSubmitVO;
import com.cm.vo.OrderVO;
import com.cm.order.websocket.WebSocketServer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import com.cm.order.config.RabbitMQConfig;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import java.util.concurrent.TimeUnit;
import java.beans.beancontext.BeanContext;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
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
    private RabbitTemplate rabbitTemplate;

    @Transactional
    public OrderSubmitVO submitOrder(@RequestBody OrdersSubmitDTO ordersSubmitDTO){
        Long userId = BaseContext.getCurrentId();//
        
        // 1. 使用 Redisson 分布式锁防止用户重复下单（防抖）
        String lockKey = "lock:order:submit:" + userId;
        RLock lock = redissonClient.getLock(lockKey);
        
        try {
            // 尝试获取锁，等待 0 秒，持有锁 5 秒后自动释放
            if (!lock.tryLock(0, 5, TimeUnit.SECONDS)) {
                throw new OrderBusinessException("您操作太快了，请稍后再试");
            }

        //处理各种异常
        //判断地址是否为空
        // 微服务调用：根据地址簿 ID 去用户微服务查询地址信息
        AddressBook addressBook = userClient.getAddressBookById(ordersSubmitDTO.getAddressBookId()).getData();
        if(addressBook==null){
            throw new AddressBookBusinessException(MessageConstant.ADDRESS_BOOK_IS_NULL);
        }
        //判断购物车是否为空
        log.info("获取到的的id:"+userId);
        ShoppingCart shoppingCart=new ShoppingCart();
        shoppingCart.setUserId(userId);
        List<ShoppingCart> shoppingCartList=shoppingCartMapper.list(shoppingCart);
        if(shoppingCartList.size()==0){
            throw new AddressBookBusinessException(MessageConstant.SHOPPING_CART_IS_NULL);
        }

        // 【防超卖思路扩展】:
        // 1. 对于高并发抢购场景，不能仅靠上面的 userId 锁防抖。
        // 2. 这里应该遍历 shoppingCartList，在 Redis 中利用 Lua 脚本扣减对应菜品/套餐的剩余库存，若扣减失败则抛出"库存不足"异常。
        // 3. 为了不破坏当前数据库结构，你的 userId 防抖已经能解决 90% 用户连点造成的异常数据问题，可以作为主要亮点讲述。
        // 4. Redis 扣减成功后，再往后执行数据库插入操作，以此来解决高并发超卖问题。

        //向订单表插入一条数据
        Orders orders=new Orders();
        BeanUtils.copyProperties(ordersSubmitDTO,orders);
        orders.setUserId(userId);
        String orderNumber = OrderNumberUtil.generateOrderNumber();
        orders.setNumber(orderNumber);
        //设置下单时间
        orders.setOrderTime(LocalDateTime.now());
        //设置支付状态
        orders.setPayStatus(Orders.UN_PAID);
        //设置订单状态
        orders.setStatus(Orders.PENDING_PAYMENT);
        //获取用户名
        // 微服务调用：去用户微服务查询用户名
        String userName = userClient.getUserNameById(userId).getData();
        orders.setUserName(userName);
        //根据地址id获取手机号
        String phone=addressBook.getPhone();
        orders.setPhone(phone);
        //设置收货地址
        String address=addressBook.getDetail();
        orders.setAddress(address);
        //设置收货人
        String consignee=addressBook.getConsignee();
        orders.setConsignee(consignee);
        orderMapper.insert(orders);

        //向订单明细表插入n条数据
        List<OrderDetail> orderDetailList=new ArrayList<>();

        for(ShoppingCart cart:shoppingCartList){
            OrderDetail orderDetail=new OrderDetail();
            BeanUtils.copyProperties(cart,orderDetail);
            orderDetail.setOrderId(orders.getId());
            orderDetailList.add(orderDetail);
        }

        orderDetailMapper.insertBatch(orderDetailList);

        //清空购物车
        shoppingCartMapper.deleteByUserId(userId);

        // 发送延迟消息到 RabbitMQ，15分钟后如果未支付，自动取消订单
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_DELAY_EXCHANGE, RabbitMQConfig.ORDER_DELAY_ROUTING_KEY, orders.getId());

        //封装响应体
        OrderSubmitVO orderSubmitVO=OrderSubmitVO.builder()
                .id(orders.getId())
                .orderNumber(orders.getNumber())
                .orderAmount(orders.getAmount())
                .orderTime(orders.getOrderTime())
                .build();
        return orderSubmitVO;
        
        } catch (InterruptedException e) {
            throw new OrderBusinessException("系统繁忙，请稍后再试");
        } finally {
            // 释放锁
            if (lock != null && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    public PageResult pageQuery(OrdersPageQueryDTO ordersPageQueryDTO){
        PageHelper.startPage(ordersPageQueryDTO.getPage(),ordersPageQueryDTO.getPageSize());
        Long userId= BaseContext.getCurrentId();
        ordersPageQueryDTO.setUserId(userId);
        //下一条sql进行分页，自动加入limit关键字分页
        Page<Orders> page = orderMapper.pageQuery(ordersPageQueryDTO);
        List<OrderVO> list=new ArrayList<>();
        //根据订单查询订单详细信息
        if(page!=null&&page.getTotal()>0){
            // 1. 提取出当前页所有的订单 ID
            List<Long> orderIds = page.getResult().stream().map(Orders::getId).collect(Collectors.toList());
            
            // 2. 一次性批量查询出这些订单包含的所有明细（需在 Mapper 中新增此方法）
            List<OrderDetail> allDetails = orderDetailMapper.getByOrderIds(orderIds);
            
            // 3. 在内存中按 orderId 进行分组，转换成 Map<orderId, List<OrderDetail>>
            Map<Long, List<OrderDetail>> detailMap = allDetails.stream().collect(Collectors.groupingBy(OrderDetail::getOrderId));

            for(Orders order:page){
                OrderVO orderVO=new OrderVO();
                BeanUtils.copyProperties(order,orderVO);
                // 4. 从内存 Map 中直接获取对应订单的明细，避免循环查库
                orderVO.setOrderDetailList(detailMap.getOrDefault(order.getId(), new ArrayList<>()));
                list.add(orderVO);
            }
        }

        return new PageResult(page.getTotal(), list);
    }

    public OrderVO orderDetail(Long id){
        List<OrderDetail> orderDetail=orderDetailMapper.getById(id);
        OrderVO orderVO=new OrderVO();
        orderVO.setOrderDetailList(orderDetail);
        Orders orders=orderMapper.getById(id);
        BeanUtils.copyProperties(orders,orderVO);
        return orderVO;
    }

    public void cancel(Long id){

        //待支付和待接单状态下，用户可直接取消订单
        //获取当前订单状态
        Orders orders=orderMapper.getById(id);
        if(orders.getStatus()==Orders.PENDING_PAYMENT||orders.getStatus()==Orders.TO_BE_CONFIRMED){
            //退款操作
            //更新订单状态
            Orders orders1=new Orders();
            orders1.setStatus(Orders.CANCELLED);
            orders1.setCancelTime(LocalDateTime.now());
            orderMapper.update(orders1);
        }
    }

    public void AgainOrder(Long id){
        // 查询当前用户id
        Long userId = BaseContext.getCurrentId();

        // 根据订单id查询当前订单详情
        List<OrderDetail> orderDetailList = orderDetailMapper.getById(id);

        // 将订单详情对象转换为购物车对象
        List<ShoppingCart> shoppingCartList = orderDetailList.stream().map(x -> {
            ShoppingCart shoppingCart = new ShoppingCart();

            // 将原订单详情里面的菜品信息重新复制到购物车对象中
            BeanUtils.copyProperties(x, shoppingCart, "id");
            shoppingCart.setUserId(userId);
            shoppingCart.setCreateTime(LocalDateTime.now());

            return shoppingCart;
        }).collect(Collectors.toList());

        // 将购物车对象批量添加到数据库
        shoppingCartMapper.insertBatch(shoppingCartList);
    }

    public void confirm(OrdersConfirmDTO ordersConfirmDTO){
        Long id = ordersConfirmDTO.getId();
        Integer status = ordersConfirmDTO.getStatus();

        if(status==Orders.TO_BE_CONFIRMED){
            orderMapper.updateState(id, status);
        }
    }

    public void reject(OrdersRejectionDTO rejectionDTO){
        Long id = rejectionDTO.getId();
        //只有待确认的订单可以拒单
        if(orderMapper.getById(id).getStatus()!=Orders.TO_BE_CONFIRMED){
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        String rejectionReason = rejectionDTO.getRejectionReason();
        LocalDateTime cancelTime = LocalDateTime.now();
        orderMapper.reject(id, rejectionReason, cancelTime);
    }

    public void complete(Long id){
        log.info("开始处理订单完成逻辑");
        orderMapper.updateState(id, Orders.COMPLETED);
        
        // 发送订单完成消息到 RabbitMQ，供报表微服务异步处理销量等统计业务
        List<OrderDetail> orderDetailList = orderDetailMapper.getById(id);
        if (orderDetailList != null && !orderDetailList.isEmpty()) {
            List<Map<String, Object>> detailsForMessage = orderDetailList.stream().map(detail -> {
                log.info("封装订单完成消息");
                Map<String, Object> map = new HashMap<>();
                map.put("name", detail.getName());
                map.put("number", detail.getNumber());
                // 【新增这一行】把订单 ID 也塞到消息里发给报表微服务
                map.put("orderId", detail.getOrderId());
                return map;
            }).collect(Collectors.toList());
            
            // 异步解耦：发送消息到 order.exchange，路由键为 order.completed
            rabbitTemplate.convertAndSend("order.exchange", "order.completed", detailsForMessage);
        }
    }

    public OrderStatisticsVO statistics(){
        Integer toBeConfirmed = orderMapper.countByStatus(Orders.TO_BE_CONFIRMED);
        Integer confirmed = orderMapper.countByStatus(Orders.CONFIRMED);
        Integer deliveryInProgress = orderMapper.countByStatus(Orders.DELIVERY_IN_PROGRESS);
        OrderStatisticsVO orderStatisticsVO = new OrderStatisticsVO();
        orderStatisticsVO.setToBeConfirmed(toBeConfirmed);
        orderStatisticsVO.setConfirmed(confirmed);
        orderStatisticsVO.setDeliveryInProgress(deliveryInProgress);
        return orderStatisticsVO;
    }

    public  void cancelOrder(OrdersCancelDTO ordersCancelDTO){
        // 1. 查询订单原状态
        Orders ordersDB = orderMapper.getById(ordersCancelDTO.getId());

        //更新取消时间，订单状态，取消原因
        LocalDateTime cancelTime = LocalDateTime.now();
        orderMapper.cancel(cancelTime, ordersCancelDTO.getId(), ordersCancelDTO.getCancelReason());

        // 2. 如果订单原本是“已完成”状态，说明销量已经记录到 Redis，此时退单需要异步扣减销量
        if (ordersDB != null && Orders.COMPLETED.equals(ordersDB.getStatus())) {
            List<OrderDetail> orderDetailList = orderDetailMapper.getById(ordersCancelDTO.getId());
            if (orderDetailList != null && !orderDetailList.isEmpty()) {
                List<Map<String, Object>> detailsForMessage = orderDetailList.stream().map(detail -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("name", detail.getName());
                    map.put("number", detail.getNumber());
                    // 【新增这一行】把订单 ID 也塞到取消消息里发给报表微服务
                    map.put("orderId", detail.getOrderId());
                    return map;
                }).collect(Collectors.toList());
                
                // 异步解耦：发送消息到 order.exchange，路由键为 order.cancelled
                rabbitTemplate.convertAndSend("order.exchange", "order.cancelled", detailsForMessage);
            }
        }
    }

    public void delivery(Long id){
        // 根据id查询订单
        Orders ordersDB = orderMapper.getById(id);

        // 校验订单是否存在，并且状态为3
        if (ordersDB == null || !ordersDB.getStatus().equals(Orders.CONFIRMED)) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        Orders orders = new Orders();
        orders.setId(ordersDB.getId());
        // 更新订单状态,状态转为派送中
        orders.setStatus(Orders.DELIVERY_IN_PROGRESS);

        orderMapper.update(orders);
    }

    public void reminder(Long id){
        // 根据id查询订单
        Orders ordersDB = orderMapper.getById(id);

        // 校验订单是否存在，并且状态为3
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        Map map=new HashMap();
        map.put("type",2);
        map.put("orderId",id);
        map.put("content","订单号："+ordersDB.getNumber());
        webSocketServer.sendToAllClient(JSON.toJSONString(map));
    }


    @Override
    public List<Map<String, Object>> getAggregatedSalesByDate(LocalDate date) {
        return orderMapper.getAggregatedSalesByDate(date);
    }
}
