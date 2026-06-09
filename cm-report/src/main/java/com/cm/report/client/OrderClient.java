package com.cm.report.client;

import com.cm.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@FeignClient("cm-order")
public interface OrderClient {

    /**
     * 内部调用：根据日期获取真实的菜品聚合销量
     */
    @GetMapping("/inner/order/sales/aggregated")
    Result<List<Map<String, Object>>> getAggregatedSalesByDate(@RequestParam("date") @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate date);
}