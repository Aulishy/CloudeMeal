package com.cm.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = "com.cm")
@EnableDiscoveryClient
@EnableFeignClients // ⚠️ 开启 OpenFeign 远程调用功能！
public class CmOrderApplication {
    public static void main(String[] args) {
        SpringApplication.run(CmOrderApplication.class, args);
    }
}