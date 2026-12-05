package com.arcadia.infrastructure;

import com.arcadia.common.exception.GlobalExceptionHandler;
import com.arcadia.common.web.RequestIdFilter;
import com.arcadia.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// AI 辅助生成（S3）：MVC 层验证，不以 Mock 代替真实 MySQL/Redis 连通验收。
@WebMvcTest(DevHealthController.class)
@ActiveProfiles("dev")
@Import({SecurityConfig.class, RequestIdFilter.class, GlobalExceptionHandler.class})
class DevHealthControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean JdbcTemplate jdbc;
    @MockitoBean StringRedisTemplate redis;

    @Test
    @SuppressWarnings("unchecked")
    void healthReturnsEnvelope() throws Exception {
        when(jdbc.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
        when(redis.execute(any(RedisCallback.class))).thenReturn("PONG");
        mvc.perform(get("/api/v1/_dev/health").header("X-Request-Id", "untrusted"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("SUCCESS"))
            .andExpect(jsonPath("$.data.mysql").value("UP"))
            .andExpect(jsonPath("$.data.redis").value("UP"))
            .andExpect(jsonPath("$.requestId").isNotEmpty())
            .andExpect(header().exists("X-Request-Id"));
    }

    @Test
    void failedDatabaseReturns503() throws Exception {
        when(jdbc.queryForObject("SELECT 1", Integer.class))
            .thenThrow(new DataAccessResourceFailureException("internal"));
        mvc.perform(get("/api/v1/_dev/health"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
            .andExpect(jsonPath("$.requestId").isNotEmpty());
    }

    @Test
    void protectedRoutesFailClosed() throws Exception {
        mvc.perform(get("/api/v1/me/profile"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
            .andExpect(jsonPath("$.requestId").isNotEmpty());
    }
}
