package com.arcadia.infrastructure.redis;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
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

    // 同一窗口中失败次数 + 正在验证的请求共同占用额度，避免并发请求穿透五次失败限制。
    // 成功只清零已完成失败，不释放其他仍在执行的请求；旧窗口的迟到完成不污染新窗口。
    private static final DefaultRedisScript<String> RESERVE_LOGIN = new DefaultRedisScript<>("""
        local key = KEYS[1]
        local kind = redis.call('TYPE', key).ok
        if kind == 'string' then
            local failures = tonumber(redis.call('GET', key))
            local ttl = redis.call('PTTL', key)
            if not failures then return 'INVALID' end
            if ttl <= 0 then ttl = tonumber(ARGV[2]) end
            redis.call('DEL', key)
            redis.call('HSET', key, 'epoch', ARGV[3], 'failures', failures, 'pending', 0)
            redis.call('PEXPIRE', key, ttl)
        elseif kind == 'none' then
            redis.call('HSET', key, 'epoch', ARGV[3], 'failures', 0, 'pending', 0)
            redis.call('PEXPIRE', key, ARGV[2])
        elseif kind ~= 'hash' then
            return 'INVALID'
        end
        local failures = tonumber(redis.call('HGET', key, 'failures'))
        local pending = tonumber(redis.call('HGET', key, 'pending'))
        local epoch = redis.call('HGET', key, 'epoch')
        local ttl = redis.call('PTTL', key)
        if not failures or not pending or not epoch or ttl < 0 then return 'INVALID' end
        if failures + pending >= tonumber(ARGV[1]) then
            return 'LIMIT:' .. math.max(1, math.ceil(ttl / 1000))
        end
        redis.call('HINCRBY', key, 'pending', 1)
        return epoch
        """, String.class);

    private static final DefaultRedisScript<Long> FINISH_LOGIN = new DefaultRedisScript<>("""
        local key = KEYS[1]
        if redis.call('HGET', key, 'epoch') ~= ARGV[1] then return 0 end
        local pending = tonumber(redis.call('HGET', key, 'pending'))
        if not pending or pending <= 0 then return -1 end
        redis.call('HINCRBY', key, 'pending', -1)
        if ARGV[2] == 'FAILURE' then
            redis.call('HINCRBY', key, 'failures', 1)
        elseif ARGV[2] == 'SUCCESS' then
            redis.call('HSET', key, 'failures', 0)
        end
        if redis.call('HGET', key, 'failures') == '0' and redis.call('HGET', key, 'pending') == '0' then
            redis.call('DEL', key)
        end
        return 1
        """, Long.class);

    public enum LoginOutcome { FAILURE, SUCCESS, CANCELLED }

    public String reserveLogin(String key, long maxFailures, Duration window) {
        try {
            String epoch = redis.execute(RESERVE_LOGIN, List.of(key),
                String.valueOf(maxFailures), String.valueOf(window.toMillis()), UUID.randomUUID().toString());
            if (epoch == null || "INVALID".equals(epoch)) {
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
            if (epoch.startsWith("LIMIT:")) {
                throw BusinessException.rateLimited(Long.parseLong(epoch.substring(6)));
            }
            return epoch;
        } catch (DataAccessException | NumberFormatException ex) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
    }

    public void finishLogin(String key, String epoch, LoginOutcome outcome) {
        try {
            Long finished = redis.execute(FINISH_LOGIN, List.of(key), epoch, outcome.name());
            if (finished == null || finished < 0) {
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }
        } catch (DataAccessException ex) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
    }
}
