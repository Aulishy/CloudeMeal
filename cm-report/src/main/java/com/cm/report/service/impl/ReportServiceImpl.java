package com.cm.report.service.impl;

import com.cm.entity.Orders;
import com.cm.report.mapper.ReportMapper;
import com.cm.report.service.ReportService;
import com.cm.report.service.SalesRankingRedisService;
import com.cm.vo.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.apache.poi.util.StringUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
public class  ReportServiceImpl implements ReportService {
    @Autowired
    private ReportMapper reportMapper;
    @Autowired
    private SalesRankingRedisService salesRankingRedisService;
    
    public TurnoverReportVO getTurnoverStatistics(LocalDate begin, LocalDate end){
        log.info("营业额数据统计：{}到{}",begin,end);
        List<LocalDate> dateList = new ArrayList<>();
        List<Double> turnoverList = new ArrayList<>();
        while (!begin.isAfter(end)){
            dateList.add(begin);
            begin = begin.plusDays(1);
        }

        for(LocalDate date : dateList){
            LocalDateTime beginTime = LocalDateTime.of(date, LocalTime.MIN);
            LocalDateTime endTime = LocalDateTime.of(date, LocalTime.MAX);
            double sum = reportMapper.getTurnoverList(beginTime, endTime);
            turnoverList.add(sum);
        }
        TurnoverReportVO turnoverReportVO = TurnoverReportVO.builder()
                .dateList(StringUtils.join(dateList,","))
                .turnoverList( StringUtils.join(turnoverList,","))
                .build();
        return turnoverReportVO;
    }

    public UserReportVO getUserStatistics(LocalDate begin, LocalDate end){
        log.info("用户数据统计：{}到{}",begin,end);
        List<LocalDate> dateList = new ArrayList<>();
        while (!begin.isAfter(end)){
            dateList.add(begin);
            begin = begin.plusDays(1);
        }

        LocalDateTime beginTime = LocalDateTime.of(dateList.get(0), LocalTime.MIN);
        LocalDateTime endTime = LocalDateTime.of(dateList.get(dateList.size() - 1), LocalTime.MAX);

        List<Map<String, Object>> newUserBatch = reportMapper.getNewUserBatch(beginTime, endTime);
        List<Map<String, Object>> totalUserBatch = reportMapper.getUserTotalBatch(null, endTime);

        Map<Object, Long> newUserMap = newUserBatch.stream()
                .collect(Collectors.toMap(
                        map -> map.get("date"),
                        map -> ((Number) map.get("count")).longValue()
                ));

        Map<Object, Long> totalUserMap = totalUserBatch.stream()
                .collect(Collectors.toMap(
                        map -> map.get("date"),
                        map -> ((Number) map.get("count")).longValue()
                ));

        List<Integer> newUserList = new ArrayList<>();
        List<Integer> totalUserList = new ArrayList<>();

        long cumulativeTotal = 0;
        for(LocalDate date : dateList){
            Long newCount = newUserMap.getOrDefault(date.toString(), 0L);
            newUserList.add(newCount.intValue());

            Long dailyTotal = totalUserMap.getOrDefault(date.toString(), 0L);
            cumulativeTotal = Math.max(cumulativeTotal, dailyTotal);
            totalUserList.add((int) cumulativeTotal);
        }

        UserReportVO userReportVO = UserReportVO.builder()
                .dateList(StringUtils.join(dateList,","))
                .totalUserList(StringUtils.join(totalUserList,","))
                .newUserList(StringUtils.join(newUserList,","))
                .build();
        return userReportVO;
    }

    public OrderReportVO getOrderStatics(LocalDate begin, LocalDate end){
        log.info("订单数据统计：{}到{}",begin,end);
        List<LocalDate> dateList = new ArrayList<>();
        while (!begin.isAfter(end)){
            dateList.add(begin);
            begin = begin.plusDays(1);
        }

        LocalDateTime beginTime = LocalDateTime.of(dateList.get(0), LocalTime.MIN);
        LocalDateTime endTime = LocalDateTime.of(dateList.get(dateList.size() - 1), LocalTime.MAX);

        List<Map<String, Object>> orderCountBatch = reportMapper.getOrderCountBatch(beginTime, endTime);
        List<Map<String, Object>> validOrderCountBatch = reportMapper.getValidOrderCountBatch(beginTime, endTime);

        Map<Object, Long> orderCountMap = orderCountBatch.stream()
                .collect(Collectors.toMap(
                        map -> map.get("date"),
                        map -> ((Number) map.get("count")).longValue()
                ));

        Map<Object, Long> validOrderCountMap = validOrderCountBatch.stream()
                .collect(Collectors.toMap(
                        map -> map.get("date"),
                        map -> ((Number) map.get("count")).longValue()
                ));

        List<Integer> orderCountList = new ArrayList<>();
        List<Integer> validOrderCountList = new ArrayList<>();

        for(LocalDate date : dateList){
            Long orderCount = orderCountMap.getOrDefault(date.toString(), 0L);
            orderCountList.add(orderCount.intValue());

            Long validOrderCount = validOrderCountMap.getOrDefault(date.toString(), 0L);
            validOrderCountList.add(validOrderCount.intValue());
        }

        OrderReportVO orderReportVO = OrderReportVO.builder()
                .dateList(StringUtils.join(dateList,","))
                .orderCountList(StringUtils.join(orderCountList,","))
                .validOrderCountList(StringUtils.join(validOrderCountList,","))
                .build();
        orderReportVO.setTotalOrderCount(orderCountMap.values().stream().mapToInt(Long::intValue).sum());
        orderReportVO.setValidOrderCount(validOrderCountMap.values().stream().mapToInt(Long::intValue).sum());
        orderReportVO.setOrderCompletionRate(orderReportVO.getValidOrderCount() * 1.0 / orderReportVO.getTotalOrderCount());
        return orderReportVO;
    }

    public SalesTop10ReportVO getTop10(LocalDate begin, LocalDate end){
        log.info("销量排名统计：{}到{}",begin,end);

        List<Map<String, Object>> salesTop10 = salesRankingRedisService.getSalesTop10(begin, end);

        List<String> nameList = salesTop10.stream()
                .map(map -> (String) map.get("name"))
                .collect(Collectors.toList());

        List<Integer> numberList = salesTop10.stream()
                .map(map -> ((Number) map.get("number")).intValue())
                .collect(Collectors.toList());

        SalesTop10ReportVO salesTop10ReportVO = SalesTop10ReportVO.builder()
                .nameList(StringUtils.join(nameList, ","))
                .numberList(StringUtils.join(numberList, ","))
                .build();
        return salesTop10ReportVO;
    }
}
