package com.cm.commodity.config;

import com.cm.utils.AliOssUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 阿里云 OSS 配置类，用于实例化 AliOssUtil 对象
 */
@Configuration
@Slf4j
public class OssConfiguration {

    @Value("${cm.alioss.endpoint}")
    private String endpoint;

    @Value("${cm.alioss.access-key-id}")
    private String accessKeyId;

    @Value("${cm.alioss.access-key-secret}")
    private String accessKeySecret;

    @Value("${cm.alioss.bucket-name}")
    private String bucketName;

    @Bean
    public AliOssUtil aliOssUtil() {
        log.info("开始创建阿里云文件上传工具类对象...");
        return new AliOssUtil(endpoint, accessKeyId, accessKeySecret, bucketName);
    }
}