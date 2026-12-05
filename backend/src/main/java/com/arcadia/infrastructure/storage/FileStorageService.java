package com.arcadia.infrastructure.storage;

// AI 辅助生成（S4.1）：遵循 S1.4 §3.3 唯一 OSS 文件存储服务接口，不提供本地文件存储。
public interface FileStorageService {
    String generateAvatarKey(long userId, String extension);

    String generateGameMediaKey(long gameId, String mediaCategory, String extension);

    void upload(String objectKey, byte[] content, String contentType);

    boolean delete(String objectKey);

    String resolveUrl(String objectKey);
}
