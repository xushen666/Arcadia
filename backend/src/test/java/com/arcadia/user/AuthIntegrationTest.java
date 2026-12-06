package com.arcadia.user;

import com.arcadia.infrastructure.redis.RedisKey;
import com.arcadia.infrastructure.redis.RateLimiter;
import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.user.security.JwtTokenProvider;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import com.arcadia.infrastructure.storage.FileStorageService;
import com.arcadia.user.entity.User;
import com.arcadia.user.enums.UserRole;
import com.arcadia.user.mapper.UserMapper;
import com.arcadia.user.security.TokenRevocationStore;
import com.arcadia.user.service.UserService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// AI 辅助生成（S4.1）：基于真实 MySQL 8.4（arcadia_test）与真实 Redis 8.2（DB 1）的 User 全链路集成测试。
// 覆盖 API-01～11、DB-01/17/18/22/24、T01～06/T08、A04 哨兵丢失锁定与轮换恢复、A05 登录限流与 A06 头像替换清理。
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @TestConfiguration
    static class MockOssTestConfig {
        @Bean
        @Primary
        InMemoryTestStorage testFileStorageService() {
            return new InMemoryTestStorage();
        }
    }

    static class InMemoryTestStorage implements FileStorageService {
        private final Map<String, byte[]> objects = new ConcurrentHashMap<>();
        private volatile boolean available = true;
        private String avatarKeyOverride;

        void setAvailable(boolean available) {
            this.available = available;
        }

        boolean exists(String key) {
            return objects.containsKey(key);
        }

        int count() {
            return objects.size();
        }

        void clear() {
            objects.clear();
            available = true;
            avatarKeyOverride = null;
        }

        @Override
        public String generateAvatarKey(long userId, String extension) {
            if (avatarKeyOverride != null) {
                return avatarKeyOverride;
            }
            return "test-oss/avatars/" + userId + "/" + UUID.randomUUID().toString().replace("-", "") + "." + extension;
        }

        @Override
        public String generateGameMediaKey(long gameId, String mediaCategory, String extension) {
            return "test-oss/games/" + gameId + "/" + mediaCategory + "/" + UUID.randomUUID().toString().replace("-", "") + "." + extension;
        }

        @Override
        public void upload(String objectKey, byte[] content, String contentType) {
            if (!available) {
                throw new com.arcadia.common.exception.BusinessException(
                    com.arcadia.common.exception.ErrorCode.STORAGE_UNAVAILABLE
                );
            }
            objects.put(objectKey, content);
        }

        @Override
        public boolean delete(String objectKey) {
            if (!available) {
                return false;
            }
            return objects.remove(objectKey) != null;
        }

        @Override
        public String resolveUrl(String objectKey) {
            if (objectKey == null || objectKey.isBlank()) {
                return null;
            }
            return "https://test-oss.arcadia.invalid/" + objectKey;
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JsonMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired StringRedisTemplate redis;
    @Autowired UserService userService;
    @Autowired UserMapper userMapper;
    @Autowired TokenRevocationStore revocationStore;
    @Autowired JwtTokenProvider tokenProvider;
    @Autowired RateLimiter rateLimiter;
    @Autowired InMemoryTestStorage testStorage;

    @BeforeEach
    void cleanIsolatedTestData() {
        testStorage.clear();
        jdbc.execute("DELETE FROM activity_logs");
        jdbc.execute("DELETE FROM email_tasks");
        jdbc.execute("DELETE FROM game_entitlements");
        jdbc.execute("DELETE FROM payments");
        jdbc.execute("DELETE FROM order_items");
        jdbc.execute("DELETE FROM orders");
        jdbc.execute("DELETE FROM cart_items");
        jdbc.execute("DELETE FROM wishlist_items");
        jdbc.execute("DELETE FROM users");

        // 仅清理测试 Redis DB 1 内的限流与已撤销键，保留安全哨兵键（避免误触发 A04 哨兵丢失）
        deleteKeysByPattern("arcadia:auth:register-limit:*");
        deleteKeysByPattern("arcadia:auth:login-limit:*");
        deleteKeysByPattern("arcadia:auth:revoked:*");
        // 仅在隔离测试 DB 中显式预置安全周期；应用自身绝不自动创建。
        String fingerprint = tokenProvider.currentSecretFingerprint();
        String marker = redis.opsForValue().get(RedisKey.AUTH_INTEGRITY_EPOCH);
        if (marker == null || !marker.startsWith(fingerprint + ":")) {
            redis.opsForValue().set(RedisKey.AUTH_INTEGRITY_EPOCH, fingerprint + ":" + UUID.randomUUID());
        }
    }

    @Test
    void registerNormalizationDuplicatesAndPrivilegeEscalationRejected() throws Exception {
        // T01 / DB-01：注册规范化用户名和邮箱为小写，省略昵称默认取规范化用户名，返回字符串 ID 且不暴露 passwordHash
        MvcResult regResult = mvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"username":"Player_One","email":"  PlayerOne@Example.COM ","password":"Password123!"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value("SUCCESS"))
            .andExpect(jsonPath("$.data.username").value("player_one"))
            .andExpect(jsonPath("$.data.nickname").value("player_one"))
            .andExpect(jsonPath("$.data.email").value("playerone@example.com"))
            .andExpect(jsonPath("$.data.role").value("PLAYER"))
            .andExpect(jsonPath("$.data.id").isString())
            .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
            .andReturn();

        JsonNode created = mapper.readTree(regResult.getResponse().getContentAsString()).get("data");
        assertTrue(created.get("id").asString().matches("^[1-9][0-9]*$"));

        // 大小写变体重复用户名 / 邮箱返回 409
        mvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"username":"PLAYER_ONE","email":"other@example.com","password":"Password123!"}
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("USERNAME_EXISTS"));

        mvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"username":"player_two","email":"PLAYERONE@example.com","password":"Password123!"}
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));

        // T02：尝试传入 role=ADMIN 或 authVersion 越权字段返回 400 INVALID_PARAMETER
        mvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"username":"hacker01","email":"h@example.com","password":"Password123!","role":"ADMIN"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));

        // T03：超过 72 UTF-8 字节密码拒绝
        String longPwd = "a".repeat(73);
        mvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"valid02\",\"email\":\"v2@example.com\",\"password\":\"" + longPwd + "\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void loginRateLimitProfilePatchPasswordChangeAndLogoutRevocation() throws Exception {
        registerPlayer("alice_01", "alice@example.com", "AlicePass#1", "Alice");

        // 登录连续 5 次密码错误返回 401，第 6 次触发 429 TOO_MANY_REQUESTS 并附带 Retry-After（T03）
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"identifier":"ALICE_01","identifierType":"USERNAME","password":"WrongPassword"}
                        """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"identifier":"alice_01","identifierType":"USERNAME","password":"AlicePass#1"}
                    """))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
            .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));

        // 邮箱方式独立维度可正常登录，并更新 lastLoginAt
        String token1 = loginAndGetToken("Alice@Example.com", "EMAIL", "AlicePass#1");

        // API-04 查询个人资料
        mvc.perform(get("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.username").value("alice_01"))
            .andExpect(jsonPath("$.data.lastLoginAt").isNotEmpty());

        // API-05 PATCH 个人资料：空对象与显式 null 均返回 400（T09），合法昵称更新成功
        mvc.perform(patch("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));

        mvc.perform(patch("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":null}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));

        mvc.perform(patch("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\"Alice Wonderland\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.nickname").value("Alice Wonderland"));

        // T05：普通玩家访问后台接口返回 403 ACCESS_DENIED
        mvc.perform(get("/api/v1/admin/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // API-06 修改密码：旧密码错误返回 409 PASSWORD_MISMATCH；修改成功后旧 JWT 因 auth_version 递增返回 401 TOKEN_INVALIDATED（DB-17 / T08）
        mvc.perform(put("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"oldPassword":"WrongOldPassword","newPassword":"AliceNewPass#2"}
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));

        mvc.perform(put("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"oldPassword":"AlicePass#1","newPassword":"AliceNewPass#2"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("SUCCESS"));

        mvc.perform(get("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("TOKEN_INVALIDATED"));

        // 使用新密码通过未触发锁定的邮箱标识重新登录，然后主动注销使当前令牌返回 401 TOKEN_REVOKED（API-03 / T04）
        String token2 = loginAndGetToken("alice@example.com", "EMAIL", "AliceNewPass#2");
        mvc.perform(post("/api/v1/auth/logout")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token2))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("SUCCESS"));

        mvc.perform(get("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token2))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("TOKEN_REVOKED"));
    }

    @Test
    void adminBootstrapCustomerManagementDisableAndReenableInvalidatesOldTokens() throws Exception {
        registerPlayer("bob_player", "bob@example.com", "BobSecret#1", "Bob");
        User bob = userMapper.selectList(null).stream()
            .filter(u -> "bob_player".equals(u.getUsername()))
            .findFirst()
            .orElseThrow();

        // 一次性安全初始化管理员（重复调用幂等跳过）
        assertTrue(userService.bootstrapAdminIfAbsent("root_admin", "admin@example.com", "AdminPass#2026", "系统管理员"));
        assertFalse(userService.bootstrapAdminIfAbsent("other_admin", "admin2@example.com", "AdminPass#2026", "Admin2"));

        String bobToken = loginAndGetToken("bob_player", "USERNAME", "BobSecret#1");
        String adminToken = loginAndGetToken("root_admin", "USERNAME", "AdminPass#2026");

        // 管理员不可访问 PLAYER 专属路径（如 /api/v1/me/cart 返回 403 ACCESS_DENIED），但可访问 AUTH 路径 /api/v1/me/profile
        mvc.perform(get("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.role").value("ADMIN"));

        mvc.perform(get("/api/v1/me/cart")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // API-09：客户列表只返回 PLAYER，不包含 ADMIN
        mvc.perform(get("/api/v1/admin/users")
                .param("keyword", "bob_player")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.total").value(1))
            .andExpect(jsonPath("$.data.items[0].username").value("bob_player"))
            .andExpect(jsonPath("$.data.items[0].status").value("ACTIVE"));

        // API-10：查询管理员自身 ID 作为客户详情返回 404 USER_NOT_FOUND（不开放管理员互查/互禁）
        User adminEntity = userMapper.selectList(null).stream()
            .filter(u -> Integer.valueOf(UserRole.ADMIN.code()).equals(u.getRole()))
            .findFirst()
            .orElseThrow();
        mvc.perform(get("/api/v1/admin/users/" + adminEntity.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));

        // API-11：禁用玩家 -> 旧令牌返回 401 ACCOUNT_DISABLED，重新登录返回 401 INVALID_CREDENTIALS
        mvc.perform(patch("/api/v1/admin/users/" + bob.getId() + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DISABLED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("DISABLED"));

        mvc.perform(get("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));

        mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"identifier":"bob_player","identifierType":"USERNAME","password":"BobSecret#1"}
                    """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        // 重新启用玩家 -> 禁用前的旧 bobToken 仍因 auth_version 已递增返回 401 TOKEN_INVALIDATED（T08）
        mvc.perform(patch("/api/v1/admin/users/" + bob.getId() + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ACTIVE\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        mvc.perform(get("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("TOKEN_INVALIDATED"));
    }

    @Test
    void avatarUploadReplaceDeleteAndStorageUnavailableHandling() throws Exception {
        registerPlayer("carol_01", "carol@example.com", "CarolPass#1", "Carol");
        String token = loginAndGetToken("carol_01", "USERNAME", "CarolPass#1");

        byte[] png1 = createPngBytes(200, 200);
        MvcResult firstUpload = mvc.perform(multipart("/api/v1/me/avatar")
                .file(new MockMultipartFile("file", "a1.png", "image/png", png1))
                .with(req -> {
                    req.setMethod("PUT");
                    return req;
                })
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.avatarUrl").isNotEmpty())
            .andReturn();
        String url1 = mapper.readTree(firstUpload.getResponse().getContentAsString())
            .path("data").path("avatarUrl").asString();
        String key1 = url1.replace("https://test-oss.arcadia.invalid/", "");
        assertTrue(testStorage.exists(key1));

        // 替换头像：旧对象等待访问期结束后由运维核实清理（DB-22 / A06）
        byte[] png2 = createPngBytes(240, 240);
        MvcResult secondUpload = mvc.perform(multipart("/api/v1/me/avatar")
                .file(new MockMultipartFile("file", "a2.png", "image/png", png2))
                .with(req -> {
                    req.setMethod("PUT");
                    return req;
                })
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.avatarUrl").isNotEmpty())
            .andReturn();
        String url2 = mapper.readTree(secondUpload.getResponse().getContentAsString())
            .path("data").path("avatarUrl").asString();
        String key2 = url2.replace("https://test-oss.arcadia.invalid/", "");
        assertNotEquals(key1, key2);
        assertTrue(testStorage.exists(key1), "旧对象在访问期未确认前不能删除");
        assertTrue(testStorage.exists(key2));

        // AI 辅助补验（S5.1）：上传完成后 MySQL 拒绝超出列长度的 Key，确认回滚才补偿。
        String rejectedKey = "test-oss/avatars/" + "a".repeat(500) + ".png";
        testStorage.avatarKeyOverride = rejectedKey;
        mvc.perform(multipart("/api/v1/me/avatar")
                .file(new MockMultipartFile("file", "rollback.png", "image/png", png1))
                .with(req -> {
                    req.setMethod("PUT");
                    return req;
                })
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
        testStorage.avatarKeyOverride = null;
        assertFalse(testStorage.exists(rejectedKey));
        assertEquals(key2, jdbc.queryForObject("SELECT avatar_key FROM users WHERE username='carol_01'", String.class));

        // OSS 故障时上传返回 503 STORAGE_UNAVAILABLE，原头像引用不受破坏
        testStorage.setAvailable(false);
        mvc.perform(multipart("/api/v1/me/avatar")
                .file(new MockMultipartFile("file", "a3.png", "image/png", png1))
                .with(req -> {
                    req.setMethod("PUT");
                    return req;
                })
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("STORAGE_UNAVAILABLE"));

        testStorage.setAvailable(true);
        // 删除头像：数据库引用清空，旧对象延迟清理，重复删除幂等成功
        mvc.perform(delete("/api/v1/me/avatar")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("SUCCESS"));
        assertTrue(testStorage.exists(key2));
        assertEquals(2, testStorage.count());
        mvc.perform(get("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.avatarUrl").isEmpty());

        mvc.perform(delete("/api/v1/me/avatar")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk());
    }

    @Test
    void redisRevocationIntegrityLossBlocksAuthEvenWhenRedisPongsAndRecoversAfterRotation() throws Exception {
        // DB-18 / T06 / S1.5 A04：验证“Redis PONG != 撤销记录完整”
        registerPlayer("dave_sec", "dave@example.com", "DaveSecret#1", "Dave");
        String oldToken = loginAndGetToken("dave_sec", "USERNAME", "DaveSecret#1");

        mvc.perform(post("/api/v1/auth/logout")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
            .andExpect(status().isOk());
        String oldJti = tokenProvider.parseAndValidate(oldToken).jti();
        assertEquals(ErrorCode.TOKEN_REVOKED,
            assertThrows(BusinessException.class, () -> revocationStore.assertNotRevoked(oldJti)).errorCode());

        // 模拟隔离测试 Redis 撤销数据与哨兵丢失，同时重新构造 Store 代表后端重启。
        redis.delete(RedisKey.revokedToken(oldJti));
        redis.delete(RedisKey.AUTH_INTEGRITY_EPOCH);
        TokenRevocationStore restartedStore = new TokenRevocationStore(redis, tokenProvider, 60);
        assertEquals(ErrorCode.AUTH_SERVICE_UNAVAILABLE,
            assertThrows(BusinessException.class, () -> restartedStore.assertNotRevoked(oldJti)).errorCode());
        assertNull(redis.opsForValue().get(RedisKey.AUTH_INTEGRITY_EPOCH));
        assertEquals("PONG", redis.getConnectionFactory().getConnection().ping());

        // 受保护接口必须拒绝放行并返回 503 AUTH_SERVICE_UNAVAILABLE
        mvc.perform(get("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("AUTH_SERVICE_UNAVAILABLE"));

        // 轮换 JWT 签名密钥恢复认证服务：旧令牌立即因签名不匹配返回 401 TOKEN_INVALID，新登录恢复正常
        String rotatedSecret = "rotated-arcadia-test-jwt-secret-key-at-least-32-bytes-" + UUID.randomUUID();
        // 测试中模拟运维持久化新密钥、预置新周期并重启；不存在请求触发的自动初始化。
        String newFingerprint = tokenProvider.rotateSecret(rotatedSecret);
        redis.opsForValue().set(RedisKey.AUTH_INTEGRITY_EPOCH, newFingerprint + ":" + UUID.randomUUID());
        new TokenRevocationStore(redis, tokenProvider, 60).ensureHealthyForIssuance();

        mvc.perform(get("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("TOKEN_INVALID"));

        String newToken = loginAndGetToken("dave_sec", "USERNAME", "DaveSecret#1");
        mvc.perform(get("/api/v1/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + newToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.username").value("dave_sec"));
    }

    @Test
    void concurrentLoginAdmissionNeverExceedsAccountBudget() throws Exception {
        String key = RedisKey.loginAccountFailureLimit("USERNAME", "concurrency_test");
        CountDownLatch start = new CountDownLatch(1);
        var futures = new ArrayList<java.util.concurrent.Future<String>>();
        try (var pool = Executors.newFixedThreadPool(12)) {
            for (int i = 0; i < 12; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    try {
                        return rateLimiter.reserveLogin(key, 5, Duration.ofMinutes(15));
                    } catch (BusinessException ex) {
                        assertEquals(ErrorCode.TOO_MANY_REQUESTS, ex.errorCode());
                        return null;
                    }
                }));
            }
            start.countDown();
            var admitted = new ArrayList<String>();
            for (var future : futures) {
                String epoch = future.get(10, TimeUnit.SECONDS);
                if (epoch != null) admitted.add(epoch);
            }
            assertEquals(5, admitted.size());
            // 一次成功不能释放其他四个仍在验证的请求占用的额度。
            rateLimiter.finishLogin(key, admitted.getFirst(), RateLimiter.LoginOutcome.SUCCESS);
            String next = rateLimiter.reserveLogin(key, 5, Duration.ofMinutes(15));
            assertEquals(ErrorCode.TOO_MANY_REQUESTS, assertThrows(BusinessException.class,
                () -> rateLimiter.reserveLogin(key, 5, Duration.ofMinutes(15))).errorCode());
            for (int i = 1; i < admitted.size(); i++) {
                rateLimiter.finishLogin(key, admitted.get(i), RateLimiter.LoginOutcome.FAILURE);
            }
            rateLimiter.finishLogin(key, next, RateLimiter.LoginOutcome.FAILURE);
            assertEquals(ErrorCode.TOO_MANY_REQUESTS, assertThrows(BusinessException.class,
                () -> rateLimiter.reserveLogin(key, 5, Duration.ofMinutes(15))).errorCode());
        }
    }

    private void registerPlayer(String username, String email, String password, String nickname) throws Exception {
        mvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format(
                    "{\"username\":\"%s\",\"email\":\"%s\",\"password\":\"%s\",\"nickname\":\"%s\"}",
                    username, email, password, nickname
                )))
            .andExpect(status().isCreated());
    }

    private String loginAndGetToken(String identifier, String type, String password) throws Exception {
        MvcResult loginResult = mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format(
                    "{\"identifier\":\"%s\",\"identifierType\":\"%s\",\"password\":\"%s\"}",
                    identifier, type, password
                )))
            .andExpect(status().isOk())
            .andReturn();
        return mapper.readTree(loginResult.getResponse().getContentAsString())
            .path("data").path("accessToken").asString();
    }

    private void deleteKeysByPattern(String pattern) {
        Set<String> keys = redis.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redis.delete(keys);
        }
    }

    private static byte[] createPngBytes(int width, int height) throws Exception {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, width, height);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
