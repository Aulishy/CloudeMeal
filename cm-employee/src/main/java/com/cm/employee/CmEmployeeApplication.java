package com.cm.employee;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication(scanBasePackages = "com.cm") // 扫描 cm-common 里面的配置类
@EnableDiscoveryClient
public class CmEmployeeApplication {
    public static void main(String[] args) {
        SpringApplication.run(CmEmployeeApplication.class, args);
    }
}