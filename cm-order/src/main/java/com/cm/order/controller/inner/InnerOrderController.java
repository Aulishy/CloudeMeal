package com.cm.order.controller.inner;

import com.cm.result.Result;
import com.cm.order.service.OrderService;
import io.swagger.annotations.Api;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/inner/order")
@Api(tags = "微服务内部调用-订单相关接口")
@Slf4j
public class InnerOrderController {

    @Autowired
    private OrderService orderService;

    @GetMapping("/sales/aggregated")
    public Result<List<Map<String, Object>>> getAggregatedSalesByDate(@RequestParam("date") @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate date) {
        log.info("【内部调用】获取 {} 的真实聚合销量", date);
        List<Map<String, Object>> salesList = orderService.getAggregatedSalesByDate(date);
        return Result.success(salesList);
    }
}