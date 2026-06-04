package com.cm.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.cm")
public class CmUserApplication {

    public static void main(String[] args) {
        SpringApplication.run(CmUserApplication.class, args);
    }

}
