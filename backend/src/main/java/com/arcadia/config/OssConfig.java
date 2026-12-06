package com.arcadia.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

// AI 辅助生成（S4.1）：绑定阿里云 OSS 配置；未配置真实凭证时允许应用正常启动。
@Configuration
@EnableConfigurationProperties(OssConfig.OssProperties.class)
public class OssConfig {
    @ConfigurationProperties(prefix = "arcadia.oss")
    public record OssProperties(
        String endpoint,
        String region,
        String bucket,
        String accessKeyId,
        String accessKeySecret,
        String prefix,
        String publicBaseUrl
    ) {
        public boolean isConfigured() {
            return notBlank(endpoint) && notBlank(region) && notBlank(bucket)
                && notBlank(accessKeyId) && notBlank(accessKeySecret);
        }

        public boolean canResolvePublicUrl() {
            return notBlank(publicBaseUrl) || (notBlank(endpoint) && notBlank(bucket));
        }

        public String normalizedPrefix() {
            if (!notBlank(prefix)) {
                return "arcadia/";
            }
            String trimmed = prefix.trim().replaceAll("^/+", "");
            if (trimmed.isEmpty()) {
                return "arcadia/";
            }
            return trimmed.endsWith("/") ? trimmed : trimmed + "/";
        }

        private static boolean notBlank(String value) {
            return value != null && !value.isBlank();
        }
    }
}
