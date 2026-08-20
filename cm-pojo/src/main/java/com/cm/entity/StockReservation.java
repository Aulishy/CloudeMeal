package com.cm.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockReservation implements Serializable {

    public static final Integer STATUS_PROCESSING = 0;
    public static final Integer STATUS_RESERVED = 1;
    public static final Integer STATUS_RELEASED = 2;
    public static final Integer STATUS_CONFIRMED = 3;

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long orderId;

    private Long dishId;

    private Integer quantity;

    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
