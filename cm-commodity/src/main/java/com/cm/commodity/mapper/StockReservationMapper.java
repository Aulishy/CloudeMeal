package com.cm.commodity.mapper;

import com.cm.entity.StockReservation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface StockReservationMapper {

    int insertProcessing(StockReservation stockReservation);

    List<StockReservation> listByOrderId(Long orderId);

    List<StockReservation> listByOrderIdAndStatus(@Param("orderId") Long orderId,
                                                  @Param("status") Integer status);

    int markReserved(@Param("orderId") Long orderId,
                     @Param("updateTime") LocalDateTime updateTime);

    int markReleased(@Param("orderId") Long orderId,
                     @Param("currentStatus") Integer currentStatus,
                     @Param("updateTime") LocalDateTime updateTime);
}
