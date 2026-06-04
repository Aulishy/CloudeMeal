package com.cm.order.mapper;

import com.cm.entity.OrderDetail;
import com.cm.entity.Orders;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OrderDetailMapper {
    void insertBatch(List<OrderDetail> orderDetailList);

    @Select("select * from order_detail where order_id=#{id}")
    List<OrderDetail> getById(Long id);

    @Select("<script>" +
            "select * from order_detail where order_id in " +
            "<foreach collection='orderIds' item='orderId' separator=',' open='(' close=')'>" +
            "#{orderId}" +
            "</foreach>" +
            "</script>")
    List<OrderDetail> getByOrderIds(@Param("orderIds") List<Long> orderIds);
}
