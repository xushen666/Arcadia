package com.arcadia.infrastructure.redis;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

// AI 辅助生成（S4.1）：基于 Redis Lua 的原子计数与窗口过期控制（S1.4 §3.3、S1.5 A05）。
@Component
public class RateLimiter {
    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> INCREMENT_SCRIPT;

    static {
        INCREMENT_SCRIPT = new DefaultRedisScript<>();
        INCREMENT_SCRIPT.setScriptText("""
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[1])
            else
                local ttl = redis.call('PTTL', KEYS[1])
                if ttl < 0 then
                    redis.call('PEXPIRE', KEYS[1], ARGV[1])
                end
            end
            local remaining = redis.call('PTTL', KEYS[1])
            return {current, remaining}
            """);
        INCREMENT_SCRIPT.setResultType(List.class);
    }

    private final StringRedisTemplate redis;

    public RateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * 原子递增计数并检查是否超过上限；若超限抛出 429 TOO_MANY_REQUESTS，若 Redis 故障抛出指定不可用错误码。
     */
    public void incrementAndCheck(String key, long maxAttempts, Duration window, ErrorCode unavailableError) {
        try {
            List<?> result = redis.execute(
                INCREMENT_SCRIPT,
                List.of(key),
                String.valueOf(window.toMillis())
            );
            if (result == null || result.size() < 2) {
                throw new BusinessException(unavailableError);
            }
            long count = ((Number) result.get(0)).longValue();
            long remainingMs = ((Number) result.get(1)).longValue();
            if (count > maxAttempts) {
                long retryAfterSeconds = Math.max(1L, (remainingMs + 999L) / 1000L);
                throw BusinessException.rateLimited(retryAfterSeconds);
            }
        } catch (DataAccessException ex) {
            throw new BusinessException(unavailableError);
        }
    }

    /**
     * 仅检查当前失败计数是否已达到上限（用于登录密码验证前拦截已锁定窗口）。
     */
    public void assertBelowThreshold(String key, long maxFailures, ErrorCode unavailableError) {
        try {
            String raw = redis.opsForValue().get(key);
            if (raw == null) {
                return;
            }
            long count = Long.parseLong(raw);
            if (count >= maxFailures) {
                Long ttlSeconds = redis.getExpire(key, TimeUnit.SECONDS);
                long retryAfter = (ttlSeconds != null && ttlSeconds > 0) ? ttlSeconds : 60L;
                throw BusinessException.rateLimited(retryAfter);
            }
        } catch (DataAccessException ex) {
            throw new BusinessException(unavailableError);
        } catch (NumberFormatException ignored) {
            // 非预期值不阻断后续正常计数覆盖
        }
    }

    public void recordFailure(String key, Duration window, ErrorCode unavailableError) {
        try {
            redis.execute(INCREMENT_SCRIPT, List.of(key), String.valueOf(window.toMillis()));
        } catch (DataAccessException ex) {
            throw new BusinessException(unavailableError);
        }
    }

    public void reset(String key, ErrorCode unavailableError) {
        try {
            redis.delete(key);
        } catch (DataAccessException ex) {
            throw new BusinessException(unavailableError);
        }
    }
}
