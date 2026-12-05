package com.bookmgt.config;

import com.aliyun.sdk.service.oss2.OSSClient;
import com.aliyun.sdk.service.oss2.credentials.StaticCredentialsProvider;
import com.bookmgt.config.properties.OssProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

@Configuration
public class OssConfig {
    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "upload.type", havingValue = "oss")
    OSSClient ossClient(OssProperties properties) {
        Assert.isTrue(StringUtils.hasText(properties.bucketName())
                        && StringUtils.hasText(properties.accessKeyId())
                        && StringUtils.hasText(properties.accessKeySecret()),
                "OSS 模式需要配置存储桶名称和访问凭据");
        return OSSClient.newBuilder()
                .endpoint(properties.endpointUrl())
                .region(properties.region())
                .credentialsProvider(new StaticCredentialsProvider(
                        properties.accessKeyId(), properties.accessKeySecret()))
                .build();
    }
}
