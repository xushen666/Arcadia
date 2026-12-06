package com.arcadia.infrastructure.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSException;
import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.config.OssConfig.OssProperties;
import com.arcadia.infrastructure.storage.impl.FileStorageServiceImpl;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.test.util.ReflectionTestUtils;

// AI 辅助生成（S5.1）：显式运行的真实 OSS 验收，仅使用专用 Bucket 内新建的随机探针对象。
class RealOssIT {
    @Test
    void verifiesV4StorageAndPublicReadPolicy() throws Exception {
        assertEquals("true", System.getenv("ARCADIA_S51_REAL_OSS"), "须显式启用真实 OSS 验收");
        assertEquals("https://oss-cn-guangzhou.aliyuncs.com", System.getenv("ARCADIA_OSS_ENDPOINT"));
        assertEquals("cn-guangzhou", System.getenv("ARCADIA_OSS_REGION"));
        assertEquals("arcadia-assets-xushen", System.getenv("ARCADIA_OSS_BUCKET"));
        assertEquals("arcadia/", System.getenv("ARCADIA_OSS_PREFIX"));
        assertEquals("https://arcadia-assets-xushen.oss-cn-guangzhou.aliyuncs.com",
            System.getenv("ARCADIA_OSS_PUBLIC_BASE_URL"));

        String secret = System.getenv("ARCADIA_OSS_ACCESS_KEY_SECRET");
        OssProperties properties = properties(secret);
        assertTrue(properties.isConfigured(), "请通过环境变量加载 RAM 凭证");
        Logger sdkLog = (Logger) LoggerFactory.getLogger("com.aliyun.oss");
        Level previousLevel = sdkLog.getLevel();
        sdkLog.setLevel(Level.OFF);
        var storage = new FileStorageServiceImpl(properties);
        var invalidStorage = new FileStorageServiceImpl(properties("invalid-" + UUID.randomUUID()));
        String gameKey = storage.generateGameMediaKey(0, "cover", "png");
        String avatarKey = storage.generateAvatarKey(0, "png");
        String deniedKey = "s51-denied/" + UUID.randomUUID() + ".png";
        byte[] image = image();
        try {
            verifyPublicObject(storage, gameKey, image);
            verifyPublicObject(storage, avatarKey, image);
            assertEquals(403, request(properties.publicBaseUrl() + "/?list-type=2", "GET", image).statusCode(),
                "匿名列举 Bucket");
            verifyDeniedPrefix(storage, properties.bucket(), deniedKey, image);
            assertRejectedUpload(invalidStorage, storage.generateAvatarKey(0, "png"), image);
        } finally {
            ReflectionTestUtils.invokeMethod(invalidStorage, "shutdown");
            ReflectionTestUtils.invokeMethod(storage, "shutdown");
            sdkLog.setLevel(previousLevel);
        }
    }

    private void verifyPublicObject(FileStorageServiceImpl storage, String key, byte[] image) throws Exception {
        String url = storage.resolveUrl(key);
        storage.upload(key, image, "image/png");
        try {
            var read = request(url, "GET", image);
            System.out.printf("OSS GET %s HTTP=%d Content-Type=%s Content-Disposition=%s x-oss-force-download=%s "
                    + "x-oss-server-side-encryption=%s%n", key, read.statusCode(), header(read, "Content-Type"),
                header(read, "Content-Disposition"), header(read, "x-oss-force-download"),
                header(read, "x-oss-server-side-encryption"));
            assertEquals(200, read.statusCode(), "匿名读取图片");
            assertEquals("image/png", header(read, "Content-Type"));
            assertEquals("AES256", header(read, "x-oss-server-side-encryption"));
            assertArrayEquals(image, read.body());
            assertEquals(403, request(url, "PUT", image).statusCode(), "匿名上传");
            assertEquals(403, request(url, "DELETE", image).statusCode(), "匿名删除");
        } finally {
            assertTrue(storage.delete(key), "清理失败，请核对探针 Key " + key);
        }
        assertEquals(404, request(url, "GET", image).statusCode(), "已删除探针");
    }

    private void verifyDeniedPrefix(FileStorageServiceImpl storage, String bucket, String key, byte[] image) {
        OSS client = ReflectionTestUtils.invokeMethod(storage, "requireClient");
        boolean uploaded = false;
        try {
            try {
                client.putObject(bucket, key, new ByteArrayInputStream(image));
                uploaded = true;
            } catch (OSSException failure) {
                assertEquals("AccessDenied", failure.getErrorCode(), "RAM 写入未授权前缀");
            }
            assertTrue(!uploaded, "RAM 写入未授权前缀意外成功");
            var delete = assertThrows(OSSException.class, () -> client.deleteObject(bucket, key));
            assertEquals("AccessDenied", delete.getErrorCode(), "RAM 删除未授权前缀");
        } finally {
            if (uploaded) {
                assertTrue(storage.delete(key), "清理失败，请核对探针 Key " + key);
            }
        }
    }

    private void assertRejectedUpload(FileStorageServiceImpl storage, String key, byte[] image) {
        try {
            storage.upload(key, image, "image/png");
        } catch (BusinessException failure) {
            assertEquals(ErrorCode.STORAGE_UNAVAILABLE, failure.errorCode(), "错误签名");
            return;
        }
        assertTrue(storage.delete(key), "清理失败，请核对探针 Key " + key);
        fail("错误签名：写入意外成功");
    }

    private OssProperties properties(String secret) {
        return new OssProperties(System.getenv("ARCADIA_OSS_ENDPOINT"), System.getenv("ARCADIA_OSS_REGION"),
            System.getenv("ARCADIA_OSS_BUCKET"), System.getenv("ARCADIA_OSS_ACCESS_KEY_ID"), secret,
            System.getenv("ARCADIA_OSS_PREFIX"), System.getenv("ARCADIA_OSS_PUBLIC_BASE_URL"));
    }

    private HttpResponse<byte[]> request(String url, String method, byte[] image) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15));
        if (method.equals("PUT")) {
            request.header("Content-Type", "image/png").PUT(HttpRequest.BodyPublishers.ofByteArray(image));
        } else {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        }
        try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()) {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        }
    }

    private String header(HttpResponse<?> response, String name) {
        return response.headers().firstValue(name).orElse("<absent>");
    }

    private byte[] image() throws Exception {
        try (var bytes = new ByteArrayOutputStream()) {
            ImageIO.write(new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB), "png", bytes);
            return bytes.toByteArray();
        }
    }
}
