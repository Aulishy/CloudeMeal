package com.cm.utils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Random;

public class OrderNumberUtil {
    /**
     * 生成订单号
     * @return 唯一订单号
     */
    public static String generateOrderNumber() {
        // 获取当前时间，格式：yyyyMMddHHmmssSSS
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMddHHmmssSSS");
        String dateStr = sdf.format(new Date());

        // 生成2位随机数（0~99）
        int random = new Random().nextInt(100);

        // 拼接成17位订单号
        return dateStr + String.format("%02d", random);
    }
}