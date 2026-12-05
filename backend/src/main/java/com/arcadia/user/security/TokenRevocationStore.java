package com.arcadia.user.security;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.infrastructure.redis.RedisKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

// AI 辅助修订（S4.1 R01）：缺失/不匹配的撤销周期不在请求中自动创建。
// 首次初始化及故障恢复由运维停服务、持久保存全新密钥、显式建立新周期后重启。
@Component
public class TokenRevocationStore {
    private static final Logger log = LoggerFactory.getLogger(TokenRevocationStore.class);
    private static final DefaultRedisScript<Long> REVOKE_SCRIPT = new DefaultRedisScript<>("""
        if redis.call('GET', KEYS[1]) ~= ARGV[1] then
            return 0
        end
        redis.call('SET', KEYS[2], '1', 'PX', ARGV[2])
        return 1
        """, Long.class);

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

    public void revoke(String jti, Instant expiresAt) {
        String marker = requireEpoch();
        long remainingMs = Math.max(0L, Duration.between(Instant.now(), expiresAt).toMillis());
        long ttlMs = Math.max(1L, remainingMs + Duration.ofSeconds(skewSeconds).toMillis());
        try {
            Long written = redis.execute(REVOKE_SCRIPT,
                List.of(RedisKey.AUTH_INTEGRITY_EPOCH, RedisKey.revokedToken(jti)),
                marker, String.valueOf(ttlMs));
            if (!Long.valueOf(1L).equals(written)) {
                markIntegrityLost("epoch_mismatch_before_revoke");
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
        } catch (DataAccessException ex) {
            log.warn("Redis unavailable during token revocation errorType={}", ex.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
    }

    public void assertNotRevoked(String jti) {
        String marker = requireEpoch();
        try {
            List<String> values = redis.opsForValue().multiGet(List.of(
                RedisKey.AUTH_INTEGRITY_EPOCH, RedisKey.revokedToken(jti)));
            if (values == null || values.size() != 2 || !marker.equals(values.get(0))) {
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

    public void ensureHealthyForIssuance() {
        String marker = requireEpoch();
        try {
            if (!marker.equals(redis.opsForValue().get(RedisKey.AUTH_INTEGRITY_EPOCH))) {
                markIntegrityLost("epoch_lost_before_issuance");
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
        } catch (DataAccessException ex) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
    }

    private synchronized String requireEpoch() {
        String fingerprint = tokenProvider.currentSecretFingerprint();
        if (integrityCompromised && fingerprint.equals(activeFingerprint)) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
        if (expectedEpochMarker != null && fingerprint.equals(activeFingerprint)) {
            return expectedEpochMarker;
        }
        try {
            String existing = redis.opsForValue().get(RedisKey.AUTH_INTEGRITY_EPOCH);
            if (existing == null || !existing.startsWith(fingerprint + ":")
                    || existing.length() <= fingerprint.length() + 1) {
                activeFingerprint = fingerprint;
                expectedEpochMarker = null;
                markIntegrityLost("startup_epoch_missing_or_wrong_key");
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
            activeFingerprint = fingerprint;
            expectedEpochMarker = existing;
            integrityCompromised = false;
            return existing;
        } catch (DataAccessException ex) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
    }

    private synchronized void markIntegrityLost(String reason) {
        if (!integrityCompromised) {
            log.error("[AUTH-INTEGRITY-LOST] reason={} action=STOP_AUTH_ROTATE_PERSISTED_KEY_AND_RESTART", reason);
        }
        integrityCompromised = true;
    }
}
