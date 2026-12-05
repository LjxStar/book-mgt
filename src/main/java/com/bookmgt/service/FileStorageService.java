package com.bookmgt.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * 图片存储业务：本地目录或阿里云 OSS，两种方式对上层透明。
 */
public interface FileStorageService {

    /**
     * 保存图片并返回可访问地址，folder 为 covers、avatars、evidence 之一。
     */
    String upload(MultipartFile file, String folder);

    /**
     * 事务提交后再删除，避免回滚后旧图已丢失。
     */
    void deleteAfterCommit(String url);

    void delete(String url);
}
