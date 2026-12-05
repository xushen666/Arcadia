package com.arcadia.infrastructure;

import com.arcadia.config.SecurityConfig;
import com.arcadia.config.JacksonConfig;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.core.JacksonException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// AI 辅助生成（S3）：MVC 层验证，不以 Mock 代替真实 MySQL/Redis 连通验收。
@WebMvcTest(controllers = DevHealthController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@ActiveProfiles("dev")
@Import({SecurityConfig.class, JacksonConfig.class})
class DevHealthControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JsonMapper mapper;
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
    void strictJsonRejectsInvalidInput() {
        assertThrows(JacksonException.class, () -> mapper.readValue("{\"value\":1,\"unknown\":2}", Example.class));
        assertThrows(JacksonException.class, () -> mapper.readValue("{\"value\":1,\"value\":2}", Example.class));
        assertThrows(JacksonException.class, () -> mapper.readValue("{\"value\":\"1\"}", Example.class));
        assertThrows(JacksonException.class, () -> mapper.readValue("{\"value\":1.5}", Example.class));
    }

    record Example(int value) {}

    // AI 辅助生成（S4.1）：校验 ID/金额使用的 String 和数组元素类型。
    @Test
    void strictJsonRequiresTextTokensForStringsAndListElements() {
        assertEquals(new TextExample("19.00", List.of("123")),
            mapper.readValue("{\"value\":\"19.00\",\"values\":[\"123\"]}", TextExample.class));
        for (String token : List.of("123", "19.00", "true")) {
            assertThrows(JacksonException.class,
                () -> mapper.readValue("{\"value\":" + token + ",\"values\":[\"123\"]}", TextExample.class));
            assertThrows(JacksonException.class,
                () -> mapper.readValue("{\"value\":\"19.00\",\"values\":[" + token + "]}", TextExample.class));
        }
    }

    record TextExample(String value, List<String> values) {}

    @Test
    void strictJsonRejectsNumericEnums() {
        assertEquals(new EnumExample(State.READY), mapper.readValue("{\"state\":\"READY\"}", EnumExample.class));
        assertThrows(JacksonException.class, () -> mapper.readValue("{\"state\":0}", EnumExample.class));
    }

    enum State { READY }

    record EnumExample(State state) {}

    @Test
    void protectedRoutesFailClosed() throws Exception {
        mvc.perform(get("/api/v1/me/profile"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
            .andExpect(jsonPath("$.requestId").isNotEmpty());
    }
}
