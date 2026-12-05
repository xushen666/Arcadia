package com.arcadia.infrastructure;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.result.Result;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// AI 辅助生成（S3）：仅开发环境的连通性探针，不是 58 个业务 API 的新增成员。
@Profile("dev & !prod")
@RestController
public class DevHealthController {
    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;

    public DevHealthController(JdbcTemplate jdbc, StringRedisTemplate redis) {
        this.jdbc = jdbc;
        this.redis = redis;
    }

    @GetMapping("/api/v1/_dev/health")
    public Result<Health> health() {
        try {
            Integer database = jdbc.queryForObject("SELECT 1", Integer.class);
            String cache = redis.execute((RedisCallback<String>) connection -> connection.ping());
            if (!Integer.valueOf(1).equals(database) || !"PONG".equals(cache)) {
                throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
            }
            return Result.success(new Health("UP", "UP"));
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
    }

    public record Health(String mysql, String redis) {}
}
