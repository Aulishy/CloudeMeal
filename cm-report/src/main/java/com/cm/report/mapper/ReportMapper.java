package com.cm.report.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
@Repository
public interface ReportMapper {

    double getTurnoverList(LocalDateTime beginTime, LocalDateTime endTime);//营业额

    List<Map<String, Object>> getUserTotalBatch(LocalDateTime beginTime, LocalDateTime endTime);//用户总数

    List<Map<String, Object>> getNewUserBatch(LocalDateTime beginTime, LocalDateTime endTime);//新增用户

    List<Map<String, Object>> getOrderCountBatch(LocalDateTime beginTime, LocalDateTime endTime);//订单总数

    List<Map<String, Object>> getValidOrderCountBatch(LocalDateTime beginTime, LocalDateTime endTime);//有效订单数

    List<Map<String, Object>> getSalesTop10(LocalDateTime beginTime, LocalDateTime endTime);//销售前十
}
