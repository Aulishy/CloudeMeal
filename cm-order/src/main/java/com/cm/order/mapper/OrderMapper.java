package com.cm.order.mapper;

import com.github.pagehelper.Page;
import com.cm.dto.OrdersPageQueryDTO;
import com.cm.entity.Category;
import com.cm.entity.Orders;
import com.cm.vo.OrderStatisticsVO;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.springframework.core.annotation.Order;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface OrderMapper {
    //订单状态 1待付款 2待接单 3已接单 4派送中 5已完成 6已取消
    int insert(Orders orders);

    Page<Orders> pageQuery(OrdersPageQueryDTO ordersPageQueryDTO);

    @Select("select * from orders where id=#{id}")
    Orders getById(Long id);

    @Update("update orders set status=#{status} ,cancel_time=#{cancelTime} where id=#{id}")
    void update(Orders orders1);

    @Update("update orders set status=#{status} where id=#{id}")
    void updateState(Long id, Integer status);

    @Update("update orders set cancel_reason=#{cancelReason},cancel_time=#{cancelTime} where id=#{id}")
    void reject(Long id, String rejectionReason, LocalDateTime cancelTime);

    @Select("select count(id) from orders where status=#{status}")
    Integer countByStatus(Integer status);

    @Update("update orders set status=6,cancel_time=#{cancelTime},cancel_reason=#{cancelReason} where id=#{id}")
    void cancel(LocalDateTime cancelTime, Long id, String cancelReason);

    @Select("select * from orders where status=#{status} and order_time<#{orderTime}")
    List<Orders> getByStatusAndOrderTimeGT(Integer status, LocalDateTime orderTime);

    List<Map<String, Object>> getAggregatedSalesByDate(LocalDate date);
}
