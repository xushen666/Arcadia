package com.arcadia.infrastructure.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.aliyun.oss.OSSClient;
import com.aliyun.oss.common.comm.SignVersion;
import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.config.OssConfig.OssProperties;
import com.arcadia.infrastructure.storage.impl.FileStorageServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

// AI 辅助生成（S5.1）：核对客户端配置与缺失配置的行为，无需真实凭证。
class FileStorageServiceTest {
    @Test
    void buildsAndReusesV4ClientWithExistingNetworkLimits() {
        var storage = new FileStorageServiceImpl(properties("cn-guangzhou"));
        try {
            OSSClient client = ReflectionTestUtils.invokeMethod(storage, "requireClient");
            var configuration = client.getClientConfiguration();
            assertEquals(SignVersion.V4, configuration.getSignatureVersion());
            assertEquals(5000, configuration.getConnectionTimeout());
            assertEquals(10000, configuration.getSocketTimeout());
            assertEquals(1, configuration.getMaxErrorRetry());
            assertSame(client, ReflectionTestUtils.invokeMethod(storage, "requireClient"));
        } finally {
            ReflectionTestUtils.invokeMethod(storage, "shutdown");
        }
    }

    @Test
    void missingRegionDisablesWritesButKeepsExistingPublicUrls() {
        var storage = new FileStorageServiceImpl(properties(""));
        String key = "arcadia/avatars/1/example.png";

        var failure = assertThrows(BusinessException.class, () -> storage.upload(key, new byte[0], "image/png"));

        assertEquals(ErrorCode.STORAGE_UNAVAILABLE, failure.errorCode());
        assertFalse(storage.delete(key));
        assertEquals("https://images.example.test/" + key, storage.resolveUrl(key));
    }

    private OssProperties properties(String region) {
        return new OssProperties("https://oss-cn-guangzhou.aliyuncs.com", region, "test-bucket",
            "placeholder", "placeholder", "arcadia/", "https://images.example.test");
    }
}
