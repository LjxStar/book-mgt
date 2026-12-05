package com.bookmgt.service.impl;

import com.aliyun.sdk.service.oss2.OSSClient;
import com.aliyun.sdk.service.oss2.models.DeleteObjectRequest;
import com.aliyun.sdk.service.oss2.models.PutObjectRequest;
import com.aliyun.sdk.service.oss2.transport.BinaryData;
import com.bookmgt.common.BizException;
import com.bookmgt.config.properties.FileStorageProperties;
import com.bookmgt.config.properties.OssProperties;
import com.bookmgt.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileStorageServiceImpl implements FileStorageService {
    private static final String LOCAL_PREFIX = "/uploads/";
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png", "webp", "image/webp");
    private static final Pattern MANAGED_KEY =
            Pattern.compile("[a-z][a-z0-9-]{0,30}/[a-f0-9-]{36}\\.(jpg|jpeg|png|webp)");

    private final FileStorageProperties storage;
    private final OssProperties oss;
    private final ObjectProvider<OSSClient> ossClients;

    public String upload(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要上传的图片");
        }
        if (file.getSize() > storage.maxSize().toBytes()) {
            throw new BizException("图片不能超过 2MB");
        }
        String filename = file.getOriginalFilename();
        int separator = filename == null ? -1 : filename.lastIndexOf('.');
        String extension = separator < 0 ? "" : filename.substring(separator + 1).toLowerCase(Locale.ROOT);
        String contentType = CONTENT_TYPES.get(extension);
        if (contentType == null || !contentType.equalsIgnoreCase(file.getContentType())) {
            throw new BizException("仅支持 JPG、JPEG、PNG、WEBP 图片");
        }

        String key = folder + "/" + UUID.randomUUID() + "." + extension;
        if (!MANAGED_KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid upload directory");
        }
        String url;
        try {
            byte[] data = file.getBytes();
            if (!matchesImageHeader(extension, data)) {
                throw new BizException("图片内容与格式不符");
            }
            if ("oss".equals(storage.type())) {
                ossClients.getObject().putObject(PutObjectRequest.newBuilder().bucket(oss.bucketName())
                        .key(key).contentType(contentType).body(BinaryData.fromBytes(data)).build());
                url = oss.publicPrefix() + key;
            } else {
                Path destination = storage.localRoot().resolve(key);
                Files.createDirectories(destination.getParent());
                try {
                    Files.write(destination, data, StandardOpenOption.CREATE_NEW);
                } catch (IOException exception) {
                    Files.deleteIfExists(destination);
                    throw exception;
                }
                url = LOCAL_PREFIX + key;
            }
        } catch (BizException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            log.warn("无法保存图片 {}", key, exception);
            throw new BizException("图片保存失败，请重试");
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        delete(url);
                    }
                }
            });
        }
        return url;
    }

    public void deleteAfterCommit(String url) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            delete(url);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                delete(url);
            }
        });
    }

    public void delete(String url) {
        if (url == null) {
            return;
        }
        try {
            if (url.startsWith(LOCAL_PREFIX)) {
                String key = url.substring(LOCAL_PREFIX.length());
                if (MANAGED_KEY.matcher(key).matches()) {
                    Files.deleteIfExists(storage.localRoot().resolve(key));
                }
            } else if ("oss".equals(storage.type()) && url.startsWith(oss.publicPrefix())) {
                String key = url.substring(oss.publicPrefix().length());
                if (MANAGED_KEY.matcher(key).matches()) {
                    ossClients.getObject().deleteObject(DeleteObjectRequest.newBuilder()
                            .bucket(oss.bucketName()).key(key).build());
                }
            }
        } catch (IOException | RuntimeException exception) {
            log.warn("无法清理图片 {}", url, exception);
        }
    }

    private boolean matchesImageHeader(String extension, byte[] data) {
        return switch (extension) {
            case "jpg", "jpeg" -> prefixAt(data, 0, 0xff, 0xd8, 0xff);
            case "png" -> prefixAt(data, 0, 0x89, 'P', 'N', 'G', 13, 10, 26, 10);
            case "webp" -> prefixAt(data, 0, 'R', 'I', 'F', 'F') && prefixAt(data, 8, 'W', 'E', 'B', 'P');
            default -> false;
        };
    }

    private boolean prefixAt(byte[] data, int offset, int... prefix) {
        if (data.length < offset + prefix.length) {
            return false;
        }
        for (int index = 0; index < prefix.length; index++) {
            if (Byte.toUnsignedInt(data[offset + index]) != prefix[index]) {
                return false;
            }
        }
        return true;
    }
}
