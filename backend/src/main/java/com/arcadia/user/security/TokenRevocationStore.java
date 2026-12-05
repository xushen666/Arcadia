package com.arcadia.user.security;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.infrastructure.redis.RedisKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

// AI 辅助生成（S4.1）：Redis JWT 撤销名单及安全状态完整性守卫（落实 S1.2 §8.3 与 S1.5 A04）。
// 不把 Redis PONG 等同于撤销记录完整：运行期通过持久化哨兵键检测实例空白重启或异常清空；
// 一旦哨兵丢失立即阻断当前密钥认证（503 AUTH_SERVICE_UNAVAILABLE），直至轮换 JWT 密钥使旧令牌全部失效。
@Component
public class TokenRevocationStore {
    private static final Logger log = LoggerFactory.getLogger(TokenRevocationStore.class);

    private final StringRedisTemplate redis;
    private final JwtTokenProvider tokenProvider;
    private final long skewSeconds;

    private volatile String activeFingerprint;
    private volatile String expectedEpochMarker;
    private volatile boolean integrityCompromised;

    public TokenRevocationStore(
        StringRedisTemplate redis,
        JwtTokenProvider tokenProvider,
        @Value("${arcadia.jwt.revocation-skew-seconds:60}") long skewSeconds
    ) {
        this.redis = redis;
        this.tokenProvider = tokenProvider;
        this.skewSeconds = Math.max(0L, skewSeconds);
    }

    /**
     * 注销写入撤销标记：先确认撤销存储完整性，再以剩余有效期 + 时钟偏差设置 TTL，写入成功才返回。
     */
    public void revoke(String jti, Instant expiresAt) {
        ensureIntegrityReady();
        long remainingSeconds = Math.max(0L, Duration.between(Instant.now(), expiresAt).getSeconds());
        Duration ttl = Duration.ofSeconds(Math.max(1L, remainingSeconds + skewSeconds));
        try {
            String currentEpoch = redis.opsForValue().get(RedisKey.AUTH_INTEGRITY_EPOCH);
            if (!expectedEpochMarker.equals(currentEpoch)) {
                markIntegrityLost("epoch_mismatch_before_revoke");
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
            redis.opsForValue().set(RedisKey.revokedToken(jti), "1", ttl);
        } catch (DataAccessException ex) {
            log.warn("Redis unavailable during token revocation errorType={}", ex.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
    }

    /**
     * 单次 MGET 同时校验安全哨兵完整性与 jti 撤销状态。
     */
    public void assertNotRevoked(String jti) {
        ensureIntegrityReady();
        try {
            List<String> values = redis.opsForValue().multiGet(List.of(
                RedisKey.AUTH_INTEGRITY_EPOCH,
                RedisKey.revokedToken(jti)
            ));
            if (values == null || values.size() < 2) {
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
            String storedEpoch = values.get(0);
            if (!expectedEpochMarker.equals(storedEpoch)) {
                markIntegrityLost("epoch_lost_or_mismatched");
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
            if (values.get(1) != null) {
                throw new BusinessException(ErrorCode.TOKEN_REVOKED);
            }
        } catch (DataAccessException ex) {
            log.warn("Redis unavailable during revocation check errorType={}", ex.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
    }

    /**
     * 确保新签发登录前撤销状态库可用且完整。
     */
    public void ensureHealthyForIssuance() {
        ensureIntegrityReady();
        try {
            String storedEpoch = redis.opsForValue().get(RedisKey.AUTH_INTEGRITY_EPOCH);
            if (!expectedEpochMarker.equals(storedEpoch)) {
                markIntegrityLost("epoch_lost_before_issuance");
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
        } catch (DataAccessException ex) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
    }

    /**
     * 轮换 JWT 签名密钥后重置安全哨兵并恢复认证服务（旧密钥签发的所有 JWT 已因签名不匹配失效）。
     */
    public synchronized void rotateSecretAndRecover(String newSecret) {
        String previousFingerprint = tokenProvider.isConfigured() ? tokenProvider.currentSecretFingerprint() : "";
        String newFingerprint = tokenProvider.rotateSecret(newSecret);
        if (newFingerprint.equals(previousFingerprint)) {
            throw new IllegalArgumentException("Rotated JWT secret must differ from the compromised secret");
        }
        String newMarker = newFingerprint + ":" + UUID.randomUUID();
        try {
            redis.opsForValue().set(RedisKey.AUTH_INTEGRITY_EPOCH, newMarker);
        } catch (DataAccessException ex) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
        this.activeFingerprint = newFingerprint;
        this.expectedEpochMarker = newMarker;
        this.integrityCompromised = false;
        log.info("[AUTH-RECOVERY] JWT signing key rotated and new revocation epoch initialized");
    }

    private void ensureIntegrityReady() {
        String fingerprint = tokenProvider.currentSecretFingerprint();
        if (integrityCompromised && fingerprint.equals(activeFingerprint)) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
        if (expectedEpochMarker != null && fingerprint.equals(activeFingerprint)) {
            return;
        }
        synchronized (this) {
            if (integrityCompromised && fingerprint.equals(activeFingerprint)) {
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
            if (expectedEpochMarker != null && fingerprint.equals(activeFingerprint)) {
                return;
            }
            try {
                String existing = redis.opsForValue().get(RedisKey.AUTH_INTEGRITY_EPOCH);
                if (existing != null && existing.startsWith(fingerprint + ":")) {
                    this.activeFingerprint = fingerprint;
                    this.expectedEpochMarker = existing;
                    this.integrityCompromised = false;
                    return;
                }
                String marker = fingerprint + ":" + UUID.randomUUID();
                if (existing == null) {
                    Boolean initialized = redis.opsForValue().setIfAbsent(RedisKey.AUTH_INTEGRITY_EPOCH, marker);
                    String authoritative = Boolean.TRUE.equals(initialized)
                        ? marker
                        : redis.opsForValue().get(RedisKey.AUTH_INTEGRITY_EPOCH);
                    if (authoritative == null || !authoritative.startsWith(fingerprint + ":")) {
                        throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
                    }
                    this.activeFingerprint = fingerprint;
                    this.expectedEpochMarker = authoritative;
                    this.integrityCompromised = false;
                } else {
                    // 检测到不同密钥指纹，以新密钥指纹覆盖建立新周期
                    redis.opsForValue().set(RedisKey.AUTH_INTEGRITY_EPOCH, marker);
                    this.activeFingerprint = fingerprint;
                    this.expectedEpochMarker = marker;
                    this.integrityCompromised = false;
                }
            } catch (DataAccessException ex) {
                log.warn("Failed to initialize Redis revocation epoch errorType={}", ex.getClass().getSimpleName());
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
        }
    }

    private synchronized void markIntegrityLost(String reason) {
        this.integrityCompromised = true;
        log.error("[AUTH-INTEGRITY-LOST] reason={} action=PAUSE_AUTH_AND_ROTATE_JWT_SECRET", reason);
    }
}
