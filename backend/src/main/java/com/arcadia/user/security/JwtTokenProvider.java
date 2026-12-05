package com.arcadia.user.security;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

// AI 辅助生成（S4.1）：单 JWT 签发与严格校验组件（HS256、iss、aud、exp、jti、ver），支持 A04 密钥轮换恢复。
@Component
public class JwtTokenProvider {
    private static final int MIN_SECRET_BYTES = 32;
    private static final String CLAIM_AUTH_VERSION = "ver";

    public record IssuedToken(String token, String jti, Instant issuedAt, Instant expiresAt, int expiresInSeconds) {}

    public record VerifiedClaims(long userId, String jti, int authVersion, Instant expiresAt) {}

    private final String issuer;
    private final String audience;
    private final int expiresInSeconds;
    private volatile KeyMaterial keyMaterial;

    public JwtTokenProvider(
        @Value("${arcadia.jwt.secret:}") String secret,
        @Value("${arcadia.jwt.issuer:arcadia}") String issuer,
        @Value("${arcadia.jwt.audience:arcadia-web}") String audience,
        @Value("${arcadia.jwt.expires-in:3600}") int expiresInSeconds
    ) {
        this.issuer = issuer;
        this.audience = audience;
        this.expiresInSeconds = expiresInSeconds;
        this.keyMaterial = buildKeyMaterialOrNull(secret);
    }

    public boolean isConfigured() {
        return keyMaterial != null;
    }

    public String currentSecretFingerprint() {
        KeyMaterial current = this.keyMaterial;
        if (current == null) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
        return current.fingerprint();
    }

    public IssuedToken issueToken(long userId, int authVersion) {
        KeyMaterial current = requireKeyMaterial();
        Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plusSeconds(expiresInSeconds);
        String jti = UUID.randomUUID().toString();

        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(issuer)
            .audience(List.of(audience))
            .subject(Long.toString(userId))
            .id(jti)
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .claim(CLAIM_AUTH_VERSION, authVersion)
            .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String encoded = current.encoder().encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(encoded, jti, issuedAt, expiresAt, expiresInSeconds);
    }

    public VerifiedClaims parseAndValidate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BusinessException(ErrorCode.TOKEN_INVALID);
        }
        KeyMaterial current = requireKeyMaterial();
        Jwt jwt;
        try {
            jwt = current.decoder().decode(rawToken);
        } catch (JwtValidationException ex) {
            boolean expired = ex.getErrors().stream().anyMatch(this::isExpiredError);
            throw new BusinessException(expired ? ErrorCode.TOKEN_EXPIRED : ErrorCode.TOKEN_INVALID);
        } catch (BadJwtException ex) {
            throw new BusinessException(ErrorCode.TOKEN_INVALID);
        } catch (JwtException ex) {
            throw new BusinessException(ErrorCode.TOKEN_INVALID);
        }

        String sub = jwt.getSubject();
        String jti = jwt.getId();
        Instant expiresAt = jwt.getExpiresAt();
        Instant issuedAt = jwt.getIssuedAt();
        Object verClaim = jwt.getClaim(CLAIM_AUTH_VERSION);
        if (sub == null || jti == null || jti.isBlank() || expiresAt == null || issuedAt == null || !(verClaim instanceof Number verNum)) {
            throw new BusinessException(ErrorCode.TOKEN_INVALID);
        }
        long userId;
        try {
            userId = Long.parseLong(sub);
        } catch (NumberFormatException ex) {
            throw new BusinessException(ErrorCode.TOKEN_INVALID);
        }
        int authVersion = verNum.intValue();
        if (userId <= 0 || authVersion <= 0) {
            throw new BusinessException(ErrorCode.TOKEN_INVALID);
        }
        return new VerifiedClaims(userId, jti, authVersion, expiresAt);
    }

    /**
     * 供密钥轮换恢复（S1.5 A04）切换新签名密钥，使旧密钥签发的所有 JWT 立即失效。
     */
    public synchronized String rotateSecret(String newSecret) {
        KeyMaterial next = buildKeyMaterialOrNull(newSecret);
        if (next == null) {
            throw new IllegalArgumentException("JWT secret must be at least 32 UTF-8 bytes");
        }
        this.keyMaterial = next;
        return next.fingerprint();
    }

    private KeyMaterial requireKeyMaterial() {
        KeyMaterial current = this.keyMaterial;
        if (current == null) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
        return current;
    }

    private KeyMaterial buildKeyMaterialOrNull(String secret) {
        if (secret == null || secret.isBlank()) {
            return null;
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            return null;
        }
        SecretKey secretKey = new SecretKeySpec(keyBytes, "HmacSHA256");
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey)
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator(Duration.ZERO);
        JwtIssuerValidator issuerValidator = new JwtIssuerValidator(issuer);
        JwtClaimValidator<List<String>> audienceValidator = new JwtClaimValidator<>(
            JwtClaimNames.AUD,
            aud -> aud != null && aud.contains(audience)
        );
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            timestampValidator,
            issuerValidator,
            audienceValidator,
            jwt -> jwt.getExpiresAt() == null
                ? OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Missing exp", null))
                : OAuth2TokenValidatorResult.success()
        ));
        return new KeyMaterial(encoder, decoder, sha256Hex(keyBytes));
    }

    private boolean isExpiredError(OAuth2Error error) {
        String desc = error.getDescription();
        return desc != null && desc.contains("Jwt expired");
    }

    private String sha256Hex(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private record KeyMaterial(NimbusJwtEncoder encoder, NimbusJwtDecoder decoder, String fingerprint) {}
}
