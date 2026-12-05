package com.bookmgt.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.nio.file.Path;

@ConfigurationProperties("upload")
public record FileStorageProperties(String type, Path localPath, DataSize maxSize) {
    public Path localRoot() {
        return localPath.toAbsolutePath().normalize();
    }
}
