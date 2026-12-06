package com.arcadia.trade;

import com.arcadia.catalog.dto.CreatePromotionDTO;
import com.arcadia.catalog.dto.UpdateGameDTO;
import com.arcadia.catalog.service.GameQueryService;
import com.arcadia.catalog.service.GameService;
import com.arcadia.catalog.service.PromotionService;
import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.infrastructure.redis.RedisKey;
import com.arcadia.trade.dto.ConfirmedItemDTO;
import com.arcadia.trade.dto.CreateOrderDTO;
import com.arcadia.trade.service.CheckoutService;
import com.arcadia.trade.service.OrderService;
import com.arcadia.trade.service.PaymentService;
import com.arcadia.trade.vo.QuoteVO;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;

// AI 辅助生成（S4.7）：MySQL 和 Redis 保持真实，仅在提交后失效脚本入口注入连接故障。
@SpringBootTest
@ActiveProfiles("test")
class CatalogCacheFailureIntegrationTest {
    @Autowired JdbcTemplate db;
    @Autowired Environment environment;
    @Autowired GameService games;
    @Autowired GameQueryService catalog;
    @Autowired PromotionService promotions;
    @Autowired CheckoutService checkout;
    @Autowired OrderService orders;
    @Autowired PaymentService payments;
    @MockitoSpyBean StringRedisTemplate redis;

    private Long playerId;
    private Long gameId;

    @BeforeEach
    void createFixtures() {
        assertEquals("arcadia_test", db.queryForObject("SELECT DATABASE()", String.class));
        assertTrue(environment.getProperty("spring.data.redis.database", Integer.class, 0) > 0);
        String name = "s47cache" + UUID.randomUUID().toString().substring(0, 8);
        db.update("""
            INSERT INTO users (username,email,password_hash,nickname,role,status,auth_version,created_at,updated_at)
            VALUES (?,?,?,?,0,1,1,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))
            """, name, name + "@example.invalid", "test-only-unused-hash", name);
        playerId = db.queryForObject("SELECT id FROM users WHERE username=?", Long.class, name);
        db.update("""
            INSERT INTO games (name,short_description,original_price,status,created_at,updated_at)
            VALUES (?, '验收用商品', 100.00, 1, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))
            """, name);
        gameId = db.queryForObject("SELECT id FROM games WHERE name=?", Long.class, name);
        db.update("""
            INSERT INTO game_media (game_id,media_type,object_key,sort_order,created_at)
            VALUES (?,0,?,0,UTC_TIMESTAMP(6))
            """, gameId, "test-only/" + name + ".png");
    }

    @AfterEach
    void removeFixtures() {
        if (playerId != null) {
            db.update("DELETE FROM email_tasks WHERE order_id IN (SELECT id FROM orders WHERE user_id=?)", playerId);
            db.update("DELETE FROM activity_logs WHERE user_id=?", playerId);
            db.update("DELETE FROM game_entitlements WHERE user_id=?", playerId);
            db.update("DELETE FROM payments WHERE order_id IN (SELECT id FROM orders WHERE user_id=?)", playerId);
            db.update("DELETE FROM order_items WHERE order_id IN (SELECT id FROM orders WHERE user_id=?)", playerId);
            db.update("DELETE FROM orders WHERE user_id=?", playerId);
            db.update("DELETE FROM users WHERE id=?", playerId);
            redis.delete(RedisKey.orderLimit(playerId));
        }
        if (gameId != null) {
            db.update("DELETE FROM activity_logs WHERE game_id=?", gameId);
            db.update("DELETE FROM promotions WHERE game_id=?", gameId);
            db.update("DELETE FROM game_media WHERE game_id=?", gameId);
            db.update("DELETE FROM games WHERE id=?", gameId);
            String cacheKey = RedisKey.gameDetailCache(gameId);
            String homeKey = RedisKey.homeCache();
            redis.delete(List.of(cacheKey, cacheKey + ":revision", homeKey, homeKey + ":revision"));
        }
    }

    @Test
    void failedPostCommitInvalidationKeepsStaleDisplayOnlyUntilPromotionBoundary() throws Exception {
        Instant startsAt = Instant.now().plusSeconds(12).truncatedTo(ChronoUnit.MILLIS);
        CreatePromotionDTO promotion = new CreatePromotionDTO();
        promotion.setGameId(gameId.toString());
        promotion.setName("S4.7 缓存边界");
        promotion.setSalePrice("80.00");
        promotion.setStartAt(startsAt.toString());
        promotion.setEndAt(startsAt.plusSeconds(60).toString());
        promotion.setEnabled(true);
        promotions.create(promotion);

        String key = RedisKey.gameDetailCache(gameId);
        assertEquals("100.00", catalog.detail(gameId, null).currentPrice());
        String originalCache = redis.opsForValue().get(key);
        assertNotNull(originalCache);
        long firstTtl = redis.getExpire(key, TimeUnit.MILLISECONDS);
        assertTrue(firstTtl > 0, "缓存应仍有效");
        assertEquals(startsAt.toEpochMilli(), expiresAt(key), "缓存须在促销生效时到期");

        AtomicBoolean fault = new AtomicBoolean(true);
        AtomicInteger failures = new AtomicInteger();
        doAnswer(invocation -> {
            if (!fault.get()) return invocation.callRealMethod();
            failures.incrementAndGet();
            throw new RedisConnectionFailureException("simulated cache invalidation failure");
        }).when(redis).execute(ArgumentMatchers.<RedisScript<Long>>any(),
            argThat(keys -> keys != null && keys.size() == 4 && keys.contains(key)), any(Object[].class));

        updatePrice("120.00");
        assertEquals(new BigDecimal("120.00"),
            db.queryForObject("SELECT original_price FROM games WHERE id=?", BigDecimal.class, gameId));
        assertEquals("120.00", checkout.quote(playerId, List.of(gameId)).totalAmount());

        var changed = assertThrows(BusinessException.class,
            () -> orders.create(playerId, UUID.randomUUID().toString(), confirmed("100.00")));
        assertEquals(ErrorCode.PRICE_CHANGED, changed.errorCode());
        assertEquals("120.00", ((QuoteVO) changed.data()).totalAmount());
        assertEquals(0L, db.queryForObject("SELECT COUNT(*) FROM orders WHERE user_id=?", Long.class, playerId));

        var order = orders.create(playerId, UUID.randomUUID().toString(), confirmed("120.00")).order();
        updatePrice("150.00");
        assertEquals("150.00", checkout.quote(playerId, List.of(gameId)).totalAmount());
        assertEquals("120.00", payments.pay(playerId, order.orderNo()).amount());
        assertEquals(3, failures.get(), "两次商品改价及支付均尝试在提交后失效");

        fault.set(false);
        assertEquals(originalCache, redis.opsForValue().get(key));
        assertEquals("100.00", catalog.detail(gameId, null).currentPrice());
        long remainingTtl = redis.getExpire(key, TimeUnit.MILLISECONDS);
        assertTrue(remainingTtl > 0 && remainingTtl < firstTtl, "缓存命中不延长过期时间");

        Instant waitUntil = startsAt.plusSeconds(3);
        // Redis 到期与 Java 价格查询使用各自的时钟，两个条件都满足后再回源。
        while (Instant.now().isBefore(waitUntil)
            && (Instant.now().isBefore(startsAt) || redis.opsForValue().get(key) != null)) {
            Thread.sleep(50);
        }
        assertNull(redis.opsForValue().get(key), "旧值应自然过期");
        var refreshed = catalog.detail(gameId, null);
        assertEquals("150.00", refreshed.originalPrice());
        assertEquals("80.00", refreshed.currentPrice());
        String renewedCache = redis.opsForValue().get(key);
        assertNotNull(renewedCache);
        assertNotEquals(originalCache, renewedCache);
        assertEquals(startsAt.plusSeconds(60).toEpochMilli(), expiresAt(key),
            "活动价格的缓存须在促销结束时到期");
    }

    private Long expiresAt(String key) {
        return redis.execute(new DefaultRedisScript<>("return redis.call('PEXPIRETIME', KEYS[1])", Long.class),
            List.of(key));
    }

    private void updatePrice(String price) {
        UpdateGameDTO patch = new UpdateGameDTO();
        patch.setOriginalPrice(price);
        assertEquals(price, games.update(gameId, patch).originalPrice());
    }

    private CreateOrderDTO confirmed(String price) {
        return new CreateOrderDTO(List.of(new ConfirmedItemDTO(gameId.toString(), price)));
    }
}
