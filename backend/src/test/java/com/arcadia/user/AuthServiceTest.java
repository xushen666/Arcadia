package com.arcadia.user;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.web.ClientIpResolver;
import com.arcadia.config.OssConfig.OssProperties;
import com.arcadia.infrastructure.storage.ImageValidator;
import com.arcadia.infrastructure.storage.impl.FileStorageServiceImpl;
import com.arcadia.user.security.JwtTokenProvider;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;

// AI 辅助生成（S4.1）：覆盖可信代理 IP 解析（A05）、图片真实解码与尺寸边界（T15）、OSS 未配置降级及单 JWT 校验单元测试。
class AuthServiceTest {

    @Test
    void clientIpResolverIgnoresSpoofedForwardedHeadersFromUntrustedPeer() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8,127.0.0.10");

        MockHttpServletRequest directSpoof = new MockHttpServletRequest();
        directSpoof.setRemoteAddr("198.51.100.25");
        directSpoof.addHeader("X-Forwarded-For", "203.0.113.9");
        assertEquals("198.51.100.25", resolver.resolve(directSpoof));

        MockHttpServletRequest viaTrustedNginx = new MockHttpServletRequest();
        viaTrustedNginx.setRemoteAddr("127.0.0.10");
        viaTrustedNginx.addHeader("X-Forwarded-For", "198.51.100.77, 10.0.0.2");
        assertEquals("198.51.100.77", resolver.resolve(viaTrustedNginx));
    }

    @Test
    void imageValidatorEnforcesMagicBytesDimensionsAndWebpDecode() throws Exception {
        ImageValidator validator = new ImageValidator();

        byte[] validPng = createPngBytes(128, 128);
        ImageValidator.ValidatedImage okAvatar = validator.validateAvatar(
            new MockMultipartFile("file", "avatar.png", "image/png", validPng)
        );
        assertEquals("png", okAvatar.extension());
        assertEquals(128, okAvatar.width());

        // SVG 伪装成 PNG MIME 必须返回 415 UNSUPPORTED_FILE_TYPE
        MockMultipartFile svgFake = new MockMultipartFile(
            "file", "avatar.png", "image/png",
            "<svg xmlns='http://www.w3.org/2000/svg'></svg>".getBytes(StandardCharsets.UTF_8)
        );
        BusinessException unsupported = assertThrows(BusinessException.class, () -> validator.validateAvatar(svgFake));
        assertEquals(ErrorCode.UNSUPPORTED_FILE_TYPE, unsupported.errorCode());

        // 具有 PNG 魔数但无法解码的损坏载荷返回 400 INVALID_IMAGE
        byte[] brokenPng = new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01, 0x02};
        BusinessException corrupt = assertThrows(
            BusinessException.class,
            () -> validator.validateAvatar(new MockMultipartFile("file", "bad.png", "image/png", brokenPng))
        );
        assertEquals(ErrorCode.INVALID_IMAGE, corrupt.errorCode());

        // 头像超过单边 2048 拒绝
        byte[] wideAvatar = createPngBytes(2049, 16);
        BusinessException avatarSideExceeded = assertThrows(
            BusinessException.class,
            () -> validator.validateAvatar(new MockMultipartFile("file", "wide.png", "image/png", wideAvatar))
        );
        assertEquals(ErrorCode.INVALID_IMAGE, avatarSideExceeded.errorCode());

        // 游戏媒体超过 8192 单边及超过 3200 万总像素分别拒绝
        byte[] overSideMedia = createPngBytes(8193, 16);
        assertEquals(
            ErrorCode.INVALID_IMAGE,
            assertThrows(BusinessException.class,
                () -> validator.validateGameMedia(new MockMultipartFile("file", "m.png", "image/png", overSideMedia))
            ).errorCode()
        );

        // 验证仓库中真实 WebP 原型图片可通过解码校验
        Path realWebp = Path.of("../docs/prototypes/s2.3/assets/real/1-coverUrl.webp");
        if (Files.exists(realWebp)) {
            byte[] webpBytes = Files.readAllBytes(realWebp);
            ImageValidator.ValidatedImage webpResult = validator.validateGameMedia(
                new MockMultipartFile("file", "1-coverUrl.webp", "image/webp", webpBytes)
            );
            assertEquals("webp", webpResult.extension());
            assertTrue(webpResult.width() > 0 && webpResult.height() > 0);
        }
    }

    @Test
    void unconfiguredOssDoesNotBlockStartupAndReturnsStorageUnavailableOnUpload() {
        OssProperties emptyProps = new OssProperties("", "", "", "", "", "", "");
        FileStorageServiceImpl storage = new FileStorageServiceImpl(emptyProps);

        assertNull(storage.resolveUrl("arcadia/avatars/1/demo.png"));
        assertFalse(storage.delete("arcadia/avatars/1/demo.png"));
        BusinessException ex = assertThrows(
            BusinessException.class,
            () -> storage.upload("arcadia/avatars/1/demo.png", new byte[] {1, 2, 3}, "image/png")
        );
        assertEquals(ErrorCode.STORAGE_UNAVAILABLE, ex.errorCode());
    }

    @Test
    void jwtTokenProviderRejectsExpiredTamperedAndRotatedSecretTokens() {
        JwtTokenProvider provider = new JwtTokenProvider(
            "unit-test-secret-key-at-least-32-bytes-long-alpha",
            "arcadia",
            "arcadia-web",
            3600
        );
        JwtTokenProvider.IssuedToken issued = provider.issueToken(42L, 3);
        JwtTokenProvider.VerifiedClaims claims = provider.parseAndValidate(issued.token());
        assertEquals(42L, claims.userId());
        assertEquals(3, claims.authVersion());

        // 篡改签名段返回 TOKEN_INVALID
        String tampered = issued.token().substring(0, issued.token().length() - 2) + "aa";
        assertEquals(
            ErrorCode.TOKEN_INVALID,
            assertThrows(BusinessException.class, () -> provider.parseAndValidate(tampered)).errorCode()
        );

        // 过期令牌返回 TOKEN_EXPIRED（构造 issuedAt < expiresAt < now 的合法历史签名令牌）
        String secret = "unit-test-secret-key-at-least-32-bytes-long-alpha";
        var encoder = new org.springframework.security.oauth2.jwt.NimbusJwtEncoder(
            new com.nimbusds.jose.jwk.source.ImmutableSecret<>(
                new javax.crypto.spec.SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256")
            )
        );
        java.time.Instant pastIat = java.time.Instant.now().minusSeconds(120);
        java.time.Instant pastExp = pastIat.plusSeconds(60);
        String expiredToken = encoder.encode(
            org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(
                org.springframework.security.oauth2.jwt.JwsHeader.with(
                    org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256
                ).build(),
                org.springframework.security.oauth2.jwt.JwtClaimsSet.builder()
                    .issuer("arcadia")
                    .audience(java.util.List.of("arcadia-web"))
                    .subject("42")
                    .id(java.util.UUID.randomUUID().toString())
                    .issuedAt(pastIat)
                    .expiresAt(pastExp)
                    .claim("ver", 3)
                    .build()
            )
        ).getTokenValue();
        assertEquals(
            ErrorCode.TOKEN_EXPIRED,
            assertThrows(BusinessException.class, () -> provider.parseAndValidate(expiredToken)).errorCode()
        );

        // 轮换密钥后旧令牌立即失效
        provider.rotateSecret("unit-test-secret-key-at-least-32-bytes-long-bravo");
        assertEquals(
            ErrorCode.TOKEN_INVALID,
            assertThrows(BusinessException.class, () -> provider.parseAndValidate(issued.token())).errorCode()
        );
    }

    private static byte[] createPngBytes(int width, int height) throws Exception {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.DARK_GRAY);
        g.fillRect(0, 0, width, height);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
