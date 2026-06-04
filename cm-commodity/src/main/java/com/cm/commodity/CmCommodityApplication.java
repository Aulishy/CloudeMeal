package com.cm.commodity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// 必须加上这行！让 Spring 去加载 cm-common 里面的切面和拦截器
@SpringBootApplication(scanBasePackages = "com.cm") 
public class CmCommodityApplication {

    public static void main(String[] args) {
        SpringApplication.run(CmCommodityApplication.class, args);
    }

}
