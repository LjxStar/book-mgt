package com.bookmgt.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

@ConfigurationProperties("aliyun.oss")
public record OssProperties(String endpoint, String region, String bucketName,
                            String accessKeyId, String accessKeySecret) {
    public String endpointUrl() {
        return endpoint.contains("://") ? endpoint : "https://" + endpoint;
    }

    public String publicPrefix() {
        return "https://" + bucketName + "." + URI.create(endpointUrl()).getHost() + "/";
    }
}
