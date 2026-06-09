package com.cm.report.task;

import lombok.extern.slf4j.Slf4j;
import com.cm.report.client.OrderClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 销量排行榜定时任务
 */
@Component
@Slf4j
public class SalesRankingTask {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    
    @Autowired
    private OrderClient orderClient;

    /**
     * 每天凌晨 2:00 执行一次：销量排行榜对账补偿
     * 作用：读取数据库真实销量，覆盖 Redis 缓存，防止 MQ 消息丢失导致的误差
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void syncSalesRanking() {
        log.info("【定时任务】开始执行销量排行榜全量对账补偿...");
        
        // 1. 获取昨天的日期
        LocalDate yesterday = LocalDate.now().minusDays(1);
        String dateStr = yesterday.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String redisKey = "sales:ranking:" + dateStr;

        // 2. 从 MySQL (通过 cm-order 接口) 获取昨天的真实聚合销量
        List<Map<String, Object>> accurateSales = orderClient.getAggregatedSalesByDate(yesterday).getData();
        
        // 3. 删除 Redis 中昨天的旧数据 (清除可能有误差的增量数据)
        stringRedisTemplate.delete(redisKey);

        // 4. 将 MySQL 的准确数据全量写入 Redis
        if (accurateSales != null && !accurateSales.isEmpty()) {
            for (Map<String, Object> sale : accurateSales) {
                String name = (String) sale.get("name");
                Number number = (Number) sale.get("number");
                if (name != null && number != null) {
                    stringRedisTemplate.opsForZSet().add(redisKey, name, number.doubleValue());
                }
            }
        }
        
        log.info("【定时任务】销量排行榜全量对账补偿完成！");
    }
}