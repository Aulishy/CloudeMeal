package com.cm.report;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.cm")
@EnableDiscoveryClient
@EnableFeignClients
@EnableScheduling
public class CmReportApplication {
    public static void main(String[] args) {
        SpringApplication.run(CmReportApplication.class, args);
    }
}