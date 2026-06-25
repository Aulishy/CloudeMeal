package com.cm.report.service.impl;

import com.cm.report.service.SalesRankingRedisService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class SalesRankingRedisServiceImpl implements SalesRankingRedisService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    private static final String RANKING_KEY_PREFIX = "sales:ranking:";

    @Override
    public void incrementSales(LocalDate date, List<Map<String, Object>> orderDetails) {
        if (orderDetails == null || orderDetails.isEmpty()) {
            return;
        }

        Object orderIdObj = orderDetails.get(0).get("orderId");
        if (orderIdObj != null) {
            String idempotentKey = "sales:processed:order:" + orderIdObj;
            Boolean isFirstTime = stringRedisTemplate.opsForValue().setIfAbsent(idempotentKey, "1", 30, TimeUnit.DAYS);
            if (Boolean.FALSE.equals(isFirstTime)) {
                log.warn("Order {} sales has already been processed, skipping duplicate increment", orderIdObj);
                return;
            }
        }

        String dateStr = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String redisKey = RANKING_KEY_PREFIX + dateStr;

        for (Map<String, Object> detail : orderDetails) {
            String dishName = (String) detail.get("name");
            Number number = (Number) detail.get("number");
            stringRedisTemplate.opsForZSet().incrementScore(redisKey, dishName, number.doubleValue());
        }
    }

    @Override
    public void decrementSales(LocalDate date, List<Map<String, Object>> orderDetails) {
        if (orderDetails == null || orderDetails.isEmpty()) {
            return;
        }

        Object orderIdObj = orderDetails.get(0).get("orderId");
        if (orderIdObj != null) {
            String idempotentKey = "sales:cancelled:order:" + orderIdObj;
            Boolean isFirstTime = stringRedisTemplate.opsForValue().setIfAbsent(idempotentKey, "1", 30, TimeUnit.DAYS);
            if (Boolean.FALSE.equals(isFirstTime)) {
                log.warn("Order {} cancellation has already been processed, skipping duplicate decrement", orderIdObj);
                return;
            }
        }

        String dateStr = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String redisKey = RANKING_KEY_PREFIX + dateStr;

        for (Map<String, Object> detail : orderDetails) {
            String dishName = (String) detail.get("name");
            Number number = (Number) detail.get("number");
            stringRedisTemplate.opsForZSet().incrementScore(redisKey, dishName, -number.doubleValue());
        }
    }

    @Override
    public List<Map<String, Object>> getSalesTop10(LocalDate begin, LocalDate end) {
        List<String> keys = new ArrayList<>();
        LocalDate current = begin;

        while (!current.isAfter(end)) {
            keys.add(RANKING_KEY_PREFIX + current.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
            current = current.plusDays(1);
        }

        if (keys.isEmpty()) {
            return Collections.emptyList();
        }

        String destKey;
        if (keys.size() == 1) {
            destKey = keys.get(0);
        } else {
            destKey = RANKING_KEY_PREFIX + "temp:" + UUID.randomUUID();
            String firstKey = keys.get(0);
            keys.remove(0);
            stringRedisTemplate.opsForZSet().unionAndStore(firstKey, keys, destKey);
            stringRedisTemplate.expire(destKey, 1, TimeUnit.MINUTES);
        }

        Set<ZSetOperations.TypedTuple<String>> top10 = stringRedisTemplate.opsForZSet().reverseRangeWithScores(destKey, 0, 9);
        List<Map<String, Object>> result = new ArrayList<>();
        if (top10 != null) {
            for (ZSetOperations.TypedTuple<String> tuple : top10) {
                Map<String, Object> map = new HashMap<>();
                map.put("name", tuple.getValue());
                map.put("number", Objects.requireNonNull(tuple.getScore()).intValue());
                result.add(map);
            }
        }
        return result;
    }
}