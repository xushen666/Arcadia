package com.arcadia.infrastructure.storage.impl;

import com.aliyun.oss.ClientBuilderConfiguration;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.common.auth.DefaultCredentialProvider;
import com.aliyun.oss.common.comm.SignVersion;
import com.aliyun.oss.model.ObjectMetadata;
import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.config.OssConfig.OssProperties;
import com.arcadia.infrastructure.storage.FileStorageService;
import jakarta.annotation.PreDestroy;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

// AI 辅助生成（S4.1）：阿里云 OSS 唯一存储实现；未配置真实凭证时正常启动并在实际存储调用时返回 503 STORAGE_UNAVAILABLE。
@Service
public class FileStorageServiceImpl implements FileStorageService {
    private static final Logger log = LoggerFactory.getLogger(FileStorageServiceImpl.class);

    private final OssProperties properties;
    private volatile OSS ossClient;

    public FileStorageServiceImpl(OssProperties properties) {
        this.properties = properties;
    }

    @Override
    public String generateAvatarKey(long userId, String extension) {
        return properties.normalizedPrefix() + "avatars/" + userId + "/" + randomId() + "." + extension;
    }

    @Override
    public String generateGameMediaKey(long gameId, String mediaCategory, String extension) {
        return properties.normalizedPrefix() + "games/" + gameId + "/" + mediaCategory + "/" + randomId() + "." + extension;
    }

    @Override
    public void upload(String objectKey, byte[] content, String contentType) {
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(content.length);
        metadata.setContentType(contentType);
        try {
            requireClient().putObject(properties.bucket().trim(), objectKey, new ByteArrayInputStream(content), metadata);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("OSS upload failed key={} errorType={}", objectKey, errorType(ex));
            throw new BusinessException(ErrorCode.STORAGE_UNAVAILABLE);
        }
    }

    @Override
    public boolean delete(String objectKey) {
        if (objectKey == null || objectKey.isBlank() || !properties.isConfigured()) {
            return false;
        }
        try {
            requireClient().deleteObject(properties.bucket().trim(), objectKey);
            return true;
        } catch (Exception ex) {
            log.warn("OSS delete failed key={} errorType={}", objectKey, errorType(ex));
            return false;
        }
    }

    @Override
    public String resolveUrl(String objectKey) {
        if (objectKey == null || objectKey.isBlank() || !properties.canResolvePublicUrl()) {
            return null;
        }
        String normalizedKey = objectKey.replaceAll("^/+", "");
        if (properties.publicBaseUrl() != null && !properties.publicBaseUrl().isBlank()) {
            String base = properties.publicBaseUrl().trim().replaceAll("/+$", "");
            return base + "/" + normalizedKey;
        }
        String rawEndpoint = properties.endpoint().trim();
        URI endpointUri = rawEndpoint.contains("://") ? URI.create(rawEndpoint) : URI.create("https://" + rawEndpoint);
        String scheme = endpointUri.getScheme() == null ? "https" : endpointUri.getScheme();
        String host = endpointUri.getHost() != null ? endpointUri.getHost() : rawEndpoint.replaceAll("^https?://", "").replaceAll("/.*$", "");
        int port = endpointUri.getPort();
        String portSuffix = port > 0 ? ":" + port : "";
        return scheme + "://" + properties.bucket().trim() + "." + host + portSuffix + "/" + normalizedKey;
    }

    private OSS requireClient() {
        if (!properties.isConfigured()) {
            throw new BusinessException(ErrorCode.STORAGE_UNAVAILABLE);
        }
        OSS current = this.ossClient;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            if (this.ossClient == null) {
                ClientBuilderConfiguration conf = new ClientBuilderConfiguration();
                conf.setConnectionTimeout(5000);
                conf.setSocketTimeout(10000);
                conf.setMaxErrorRetry(1);
                // AI 辅助修订（S5.1）：V4 签名的凭证范围使用显式配置的 Region ID。
                conf.setSignatureVersion(SignVersion.V4);
                this.ossClient = OSSClientBuilder.create()
                    .endpoint(properties.endpoint().trim())
                    .region(properties.region().trim())
                    .credentialsProvider(new DefaultCredentialProvider(
                        properties.accessKeyId().trim(), properties.accessKeySecret().trim()))
                    .clientConfiguration(conf)
                    .build();
            }
            return this.ossClient;
        }
    }

    private String randomId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private String errorType(Exception ex) {
        if (ex instanceof OSSException ossError && ossError.getErrorCode() != null
            && ossError.getErrorCode().matches("[A-Za-z]{1,64}")) {
            return ossError.getErrorCode();
        }
        return ex.getClass().getSimpleName();
    }

    @PreDestroy
    void shutdown() {
        OSS current = this.ossClient;
        if (current != null) {
            current.shutdown();
        }
    }
}
