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
public class OrderOutboxMessage implements Serializable {

    public static final Integer STATUS_PENDING = 0;
    public static final Integer STATUS_SENDING = 1;
    public static final Integer STATUS_SENT = 2;
    public static final Integer STATUS_RETRY = 3;
    public static final Integer STATUS_DEAD = 4;

    public static final String PAYLOAD_TYPE_LONG = "LONG";
    public static final String PAYLOAD_TYPE_JSON = "JSON";
    public static final String PAYLOAD_TYPE_OBJECT = "OBJECT";

    private Long id;

    private String exchangeName;

    private String routingKey;

    private String payload;

    private String payloadType;

    private Integer status;

    private Integer retryCount;

    private Integer maxRetryCount;

    private LocalDateTime nextRetryTime;

    private String lastError;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private LocalDateTime sentTime;
}
