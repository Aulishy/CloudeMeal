package com.cm.order.mapper;

import com.cm.entity.OrderOutboxMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OrderOutboxMessageMapper {

    int insert(OrderOutboxMessage message);

    OrderOutboxMessage getById(Long id);

    List<OrderOutboxMessage> listReadyMessages(@Param("now") LocalDateTime now, @Param("limit") Integer limit);

    List<OrderOutboxMessage> listByStatus(@Param("status") Integer status, @Param("limit") Integer limit);

    int markSending(@Param("id") Long id, @Param("updateTime") LocalDateTime updateTime);

    int markSent(@Param("id") Long id,
                 @Param("sentTime") LocalDateTime sentTime,
                 @Param("updateTime") LocalDateTime updateTime);

    int markFailed(@Param("id") Long id,
                   @Param("maxRetryCount") Integer maxRetryCount,
                   @Param("nextRetryTime") LocalDateTime nextRetryTime,
                   @Param("lastError") String lastError,
                   @Param("updateTime") LocalDateTime updateTime);

    int recoverStuckSendingMessages(@Param("thresholdTime") LocalDateTime thresholdTime,
                                    @Param("maxRetryCount") Integer maxRetryCount,
                                    @Param("nextRetryTime") LocalDateTime nextRetryTime,
                                    @Param("lastError") String lastError,
                                    @Param("updateTime") LocalDateTime updateTime);

    int resetToPending(@Param("id") Long id,
                       @Param("nextRetryTime") LocalDateTime nextRetryTime,
                       @Param("updateTime") LocalDateTime updateTime);
}
