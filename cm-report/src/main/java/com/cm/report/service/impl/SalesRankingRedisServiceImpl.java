package com.cm.report.service.impl;

import com.cm.report.service.SalesRankingRedisService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Async;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class SalesRankingRedisServiceImpl implements SalesRankingRedisService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    private static final String RANKING_KEY_PREFIX = "sales:ranking:";

    @Override
    @Async
    public void incrementSales(LocalDate date, List<Map<String, Object>> orderDetails) {
        if (orderDetails == null || orderDetails.isEmpty()) {
            return;
        }

        // 1. 幂等性校验：从明细数据中提取 orderId
        Object orderIdObj = orderDetails.get(0).get("orderId");
        if (orderIdObj != null) {
            String idempotentKey = "sales:processed:order:" + orderIdObj;
            // SETNX：如果键不存在则设置成功（返回 true），并设置 30 天过期时间防止占用过多内存
            Boolean isFirstTime = stringRedisTemplate.opsForValue().setIfAbsent(idempotentKey, "1", 30, TimeUnit.DAYS);
            if (Boolean.FALSE.equals(isFirstTime)) {
                log.warn("订单 {} 的销量已统计过，跳过重复处理", orderIdObj);
                return;
            }
        }

        // 2. 如果是第一次处理，正常增加销量
        String dateStr = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String redisKey = RANKING_KEY_PREFIX + dateStr;

        for (Map<String, Object> detail : orderDetails) {
            String dishName = (String) detail.get("name");
            // 注意：这里需要确保 detail 里的 number 能被安全转换为 double
            Number number = (Number) detail.get("number");
            // ZINCRBY：给有序集合中指定成员的分数加上增量
            stringRedisTemplate.opsForZSet().incrementScore(redisKey, dishName, number.doubleValue());
        }
    }

    @Override
    @Async
    public void decrementSales(LocalDate date, List<Map<String, Object>> orderDetails) {
        if (orderDetails == null || orderDetails.isEmpty()) {
            return;
        }

        // 1. 幂等性校验：提取 orderId，防止重复扣减销量
        Object orderIdObj = orderDetails.get(0).get("orderId");
        if (orderIdObj != null) {
            // 注意：取消订单的防重 Key 必须和完成订单区分开！
            String idempotentKey = "sales:cancelled:order:" + orderIdObj;
            Boolean isFirstTime = stringRedisTemplate.opsForValue().setIfAbsent(idempotentKey, "1", 30, TimeUnit.DAYS);
            if (Boolean.FALSE.equals(isFirstTime)) {
                log.warn("订单 {} 的取消销量已处理过，跳过重复扣减", orderIdObj);
                return;
            }
        }

        // 2. 如果是第一次处理，正常扣减销量
        String dateStr = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String redisKey = RANKING_KEY_PREFIX + dateStr;

        for (Map<String, Object> detail : orderDetails) {
            String dishName = (String) detail.get("name");
            Number number = (Number) detail.get("number");
            // ZINCRBY：给有序集合中指定成员的分数减去增量（通过传入负数实现）
            stringRedisTemplate.opsForZSet().incrementScore(redisKey, dishName, -number.doubleValue());
        }
    }

    @Override
    public List<Map<String, Object>> getSalesTop10(LocalDate begin, LocalDate end) {
        List<String> keys = new ArrayList<>();
        LocalDate current = begin;

        // 1. 收集目标时间区间内每一天的 Redis Key
        while (!current.isAfter(end)) {
            keys.add(RANKING_KEY_PREFIX + current.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
            current = current.plusDays(1);
        }

        if (keys.isEmpty()) {
            return Collections.emptyList();
        }

        String destKey;
        if (keys.size() == 1) {
            // 2A. 如果只查询一天，直接使用当天的 Key
            destKey = keys.get(0);
        } else {
            // 2B. 跨越多天，使用 ZUNIONSTORE 进行集合合并（将分数相加）
            destKey = RANKING_KEY_PREFIX + "temp:" + UUID.randomUUID().toString();
            String firstKey = keys.get(0);
            keys.remove(0);
            stringRedisTemplate.opsForZSet().unionAndStore(firstKey, keys, destKey);
            // 临时 Key 仅仅用于此次查询，设置 1 分钟后自动过期清理
            stringRedisTemplate.expire(destKey, 1, TimeUnit.MINUTES);
        }

        // 3. 使用 ZREVRANGEBYSCORE 倒序获取前 10 名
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