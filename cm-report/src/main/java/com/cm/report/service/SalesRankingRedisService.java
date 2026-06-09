package com.cm.report.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface SalesRankingRedisService {

    void incrementSales(LocalDate date, List<Map<String, Object>> orderDetails);

    void decrementSales(LocalDate date, List<Map<String, Object>> orderDetails);

    List<Map<String, Object>> getSalesTop10(LocalDate begin, LocalDate end);

}