package com.arcadia.trade;
import com.arcadia.trade.service.*;
import com.arcadia.trade.dto.*;
import com.arcadia.trade.enums.*;
import com.arcadia.trade.vo.*;
import com.arcadia.catalog.enums.GameStatus;
import com.arcadia.library.service.*;
import com.arcadia.common.exception.*;
import com.arcadia.infrastructure.redis.RedisKey;
import com.arcadia.notification.service.EmailTaskService;
import com.arcadia.notification.vo.EmailContentVO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import java.util.*;
import java.util.concurrent.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

// AI 辅助生成（S4.4）：隔离 MySQL/Redis 中实际提交的多事务回归；不调用真实 SMTP/OSS。
@SpringBootTest @ActiveProfiles("test")
class TradeIntegrationTest {
    @Autowired JdbcTemplate db;
    @Autowired Environment env;
    @Autowired StringRedisTemplate redis;
    @Autowired CheckoutService checkout;
    @Autowired OrderService orders;
    @Autowired PaymentService payments;
    @Autowired OrderQueryService query;
    @Autowired CartService cart;
    @Autowired WishlistService wishlist;
    @Autowired LibraryService library;
    @MockitoSpyBean EmailTaskService emailTasks;
    private Long uid,gid,secondGameId;
    private String prefix;
    @BeforeEach void setup(){
        assertEquals("arcadia_test",db.queryForObject("SELECT DATABASE()",String.class));
        assertTrue(env.getProperty("spring.data.redis.database",Integer.class,0)>0);
        prefix="trade_"+UUID.randomUUID().toString().replace("-","").substring(0,20);
        db.update("INSERT INTO users(username,email,password_hash,nickname,role,status,auth_version,created_at,updated_at) VALUES(?,?,?,?,0,1,1,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",prefix,prefix+"@example.invalid","test-only-unused-hash",prefix);
        uid=db.queryForObject("SELECT id FROM users WHERE username=?",Long.class,prefix);
        db.update("INSERT INTO games(name,short_description,original_price,status,created_at,updated_at) VALUES(?,? ,100.00,1,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",prefix,"测试游戏");
        gid=db.queryForObject("SELECT id FROM games WHERE name=?",Long.class,prefix);
    }
    @AfterEach void cleanup(){
        if(uid!=null){
            db.update("DELETE FROM email_tasks WHERE order_id IN (SELECT id FROM orders WHERE user_id=?)",uid);
            db.update("DELETE FROM activity_logs WHERE user_id=?",uid);
            db.update("DELETE FROM game_entitlements WHERE user_id=?",uid);
            db.update("DELETE FROM payments WHERE order_id IN (SELECT id FROM orders WHERE user_id=?)",uid);
            db.update("DELETE FROM order_items WHERE order_id IN (SELECT id FROM orders WHERE user_id=?)",uid);
            db.update("DELETE FROM orders WHERE user_id=?",uid);
            db.update("DELETE FROM wishlist_items WHERE user_id=?",uid);
            db.update("DELETE FROM cart_items WHERE user_id=?",uid);
            db.update("DELETE FROM users WHERE id=?",uid);redis.delete(RedisKey.orderLimit(uid));
        }
        if(gid!=null){db.update("DELETE FROM games WHERE id=?",gid);redis.delete(RedisKey.gameDetailCache(gid));}
        if(secondGameId!=null){db.update("DELETE FROM games WHERE id=?",secondGameId);}
        if(uid!=null)redis.delete(RedisKey.homeCache());
    }
    private CreateOrderDTO body(String price){return new CreateOrderDTO(List.of(new ConfirmedItemDTO(gid.toString(),price)));}
    private String key(){return UUID.randomUUID().toString();}

    private CreateOrderDTO twoGameOrder() {
        String name = prefix + "_second";
        db.update("INSERT INTO games(name,short_description,original_price,status,created_at,updated_at) VALUES(?,?,100.00,1,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))", name, "测试游戏");
        secondGameId = db.queryForObject("SELECT id FROM games WHERE name=?", Long.class, name);
        return new CreateOrderDTO(List.of(new ConfirmedItemDTO(gid.toString(), "100.00"),
            new ConfirmedItemDTO(secondGameId.toString(), "100.00")));
    }

    @Test
    void changedItemPricesRequireNewConfirmationEvenWhenTotalIsUnchanged() {
        var request = twoGameOrder();
        db.update("UPDATE games SET original_price=80.00 WHERE id=?", gid);
        db.update("UPDATE games SET original_price=120.00 WHERE id=?", secondGameId);

        var exception = assertThrows(BusinessException.class, () -> orders.create(uid, key(), request));
        assertEquals(ErrorCode.PRICE_CHANGED, exception.errorCode());
        assertEquals("200.00", ((QuoteVO) exception.data()).totalAmount());
        assertEquals(0L, count("SELECT COUNT(*) FROM orders WHERE user_id=?"));
    }

    @Test
    void quoteRejectsTotalsAboveTheDatabaseMoneyLimit() {
        twoGameOrder();
        db.update("UPDATE games SET original_price=5000000000.00 WHERE id=?", gid);
        db.update("UPDATE games SET original_price=4999999999.99 WHERE id=?", secondGameId);
        var ids = List.of(gid, secondGameId);
        assertEquals("9999999999.99", checkout.quote(uid, ids).totalAmount());
        db.update("UPDATE games SET original_price=5000000000.00 WHERE id=?", secondGameId);
        assertEquals(ErrorCode.INVALID_PARAMETER,
            assertThrows(BusinessException.class, () -> checkout.quote(uid, ids)).errorCode());
    }

    @Test
    void expiredPromotionAndLaterArchivePreserveTheOrderAndEntitlementSnapshots() {
        db.update("""
            INSERT INTO promotions (game_id,name,sale_price,start_at,end_at,enabled,created_at,updated_at)
            VALUES (?, 'snapshot', 60.00, UTC_TIMESTAMP(6)-INTERVAL 5 MINUTE, UTC_TIMESTAMP(6)+INTERVAL 5 MINUTE,
                    1, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))
            """, gid);
        try {
            String no = orders.create(uid, key(), body("60.00")).order().orderNo();
            db.update("UPDATE promotions SET end_at=UTC_TIMESTAMP(6)-INTERVAL 1 SECOND WHERE game_id=?", gid);
            assertEquals("100.00", checkout.quote(uid, List.of(gid)).totalAmount());
            assertEquals("60.00", payments.pay(uid, no).amount());
            db.update("UPDATE games SET name=?,original_price=150.00,status=? WHERE id=?",
                prefix + "_renamed", GameStatus.ARCHIVED.code(), gid);

            var detail = query.detail(uid, no);
            assertEquals("60.00", detail.totalAmount());
            assertEquals(prefix, detail.items().getFirst().gameName());
            assertEquals("100.00", detail.items().getFirst().originalPrice());
            assertEquals(GameStatus.ARCHIVED, library.detail(uid, gid).game().status());
        } finally {
            db.update("DELETE FROM promotions WHERE game_id=?", gid);
        }
    }
    @Test void quoteChangeAndSnapshotPaymentAreIndependent(){
        assertEquals("100.00",checkout.quote(uid,List.of(gid)).totalAmount());
        db.update("UPDATE games SET original_price=120.00 WHERE id=?",gid);
        var changed=assertThrows(BusinessException.class,()->orders.create(uid,key(),body("100.00")));
        assertEquals(ErrorCode.PRICE_CHANGED,changed.errorCode());assertEquals("120.00",((QuoteVO)changed.data()).totalAmount());
        assertEquals(0L,db.queryForObject("SELECT COUNT(*) FROM orders WHERE user_id=?",Long.class,uid));
        cart.add(uid,gid);wishlist.add(uid,gid);
        String k=key();var created=orders.create(uid,k,body("120.00"));assertFalse(created.replay());
        db.update("UPDATE games SET original_price=150.00 WHERE id=?",gid);
        var replay=orders.create(uid,k,body("120.00"));assertTrue(replay.replay());assertEquals(created.order().orderNo(),replay.order().orderNo());
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT,assertThrows(BusinessException.class,()->orders.create(uid,k,body("150.00"))).errorCode());
        var paid=payments.pay(uid,created.order().orderNo());
        assertEquals("120.00",paid.amount());assertEquals(paid.paymentNo(),payments.pay(uid,paid.orderNo()).paymentNo());
        assertTrue(library.owned(uid,gid));assertEquals(0,cart.list(uid).items().size());
        assertEquals(0L,db.queryForObject("SELECT COUNT(*) FROM wishlist_items WHERE user_id=?",Long.class,uid));
        assertEquals(1L,db.queryForObject("SELECT COUNT(*) FROM email_tasks e JOIN orders o ON e.order_id=o.id WHERE o.user_id=?",Long.class,uid));
        assertEquals(1L,db.queryForObject("SELECT COUNT(*) FROM activity_logs WHERE user_id=? AND action_type=1",Long.class,uid));
    }
    @Test void competingOrdersGrantOneEntitlement() throws Exception {
        var a=orders.create(uid,key(),body("100.00")).order().orderNo();
        var b=orders.create(uid,key(),body("100.00")).order().orderNo();
        CountDownLatch start=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)){
            List<Future<Boolean>> outcomes=new ArrayList<>();
            for(String no:List.of(a,b))outcomes.add(pool.submit(()->{start.await();try{payments.pay(uid,no);return true;}catch(BusinessException e){assertEquals(ErrorCode.GAME_ALREADY_OWNED,e.errorCode());return false;}}));
            start.countDown();int success=0;for(var f:outcomes)if(f.get(30,TimeUnit.SECONDS))success++;assertEquals(1,success);
        }
        assertEquals(1L,db.queryForObject("SELECT COUNT(*) FROM game_entitlements WHERE user_id=?",Long.class,uid));
        assertEquals(1L,db.queryForObject("SELECT COUNT(*) FROM payments p JOIN orders o ON o.id=p.order_id WHERE o.user_id=?",Long.class,uid));
    }
    @Test void expirationCommitsAndZeroAmountUsesFreeClaim(){
        var expired=orders.create(uid,key(),body("100.00")).order().orderNo();
        db.update("UPDATE orders SET created_at=UTC_TIMESTAMP(6)-INTERVAL 2 HOUR,expires_at=UTC_TIMESTAMP(6)-INTERVAL 1 HOUR WHERE order_no=?",expired);
        assertEquals(ErrorCode.ORDER_EXPIRED,assertThrows(BusinessException.class,()->payments.pay(uid,expired)).errorCode());
        assertEquals(OrderStatus.CANCELLED,query.detail(uid,expired).status());
        db.update("UPDATE games SET original_price=0.00 WHERE id=?",gid);
        var free=orders.create(uid,key(),body("0.00")).order().orderNo();
        assertEquals(PaymentMethod.FREE_CLAIM,payments.pay(uid,free).paymentMethod());
    }

    @Test
    void concurrentIdenticalRequestsCreateOneOrderAndReplayItsSnapshot() throws Exception {
        String requestKey = key();
        CreateOrderDTO request = body("100.00");
        var results = concurrently(() -> orders.create(uid, requestKey, request),
            () -> orders.create(uid, requestKey, request));

        assertNotEquals(results.getFirst().replay(), results.getLast().replay());
        assertEquals(results.getFirst().order().orderNo(), results.getLast().order().orderNo());
        assertEquals(results.getFirst().order().items(), results.getLast().order().items());
        assertEquals(1L, count("SELECT COUNT(*) FROM orders WHERE user_id=?"));
        assertEquals(1L, count("SELECT COUNT(*) FROM order_items i JOIN orders o ON o.id=i.order_id WHERE o.user_id=?"));
    }

    @Test
    void concurrentPaymentOfTheSameOrderReturnsOnePaymentResult() throws Exception {
        String no = orders.create(uid, key(), body("100.00")).order().orderNo();
        var results = concurrently(() -> payments.pay(uid, no), () -> payments.pay(uid, no));

        assertEquals(results.getFirst(), results.getLast());
        assertEquals(OrderStatus.COMPLETED, query.detail(uid, no).status());
        assertPaidEffects(1L);
    }

    @Test
    void concurrentPaymentAndCancellationLeaveOnlyTheWinningTerminalState() throws Exception {
        cart.add(uid, gid);
        String no = orders.create(uid, key(), body("100.00")).order().orderNo();
        var rejections = concurrently(
            () -> rejectionOf(() -> payments.pay(uid, no)),
            () -> rejectionOf(() -> orders.cancel(uid, no)));

        var order = query.detail(uid, no);
        if (order.status() == OrderStatus.COMPLETED) {
            assertEquals(List.of(Optional.empty(), Optional.of(ErrorCode.ORDER_STATE_CONFLICT)), rejections);
            assertNotNull(order.payment());
            assertPaidEffects(1L);
            assertEquals(0, cart.list(uid).items().size());
        } else {
            assertEquals(OrderStatus.CANCELLED, order.status());
            assertEquals(List.of(Optional.of(ErrorCode.ORDER_STATE_CONFLICT), Optional.empty()), rejections);
            assertNull(order.payment());
            assertPaidEffects(0L);
            assertEquals(1, cart.list(uid).items().size());
        }
    }

    @Test
    void emailEnqueueFailureRollsBackPaymentEntitlementLogAndRelationCleanup() {
        var request = twoGameOrder();
        cart.add(uid, gid);
        wishlist.add(uid, gid);
        cart.add(uid, secondGameId);
        wishlist.add(uid, secondGameId);
        String no = orders.create(uid, key(), request).order().orderNo();
        EmailTaskService target = AopTestUtils.getUltimateTargetObject(emailTasks);
        doAnswer(call -> {
            // 通过交易线程的 JDBC 连接确认已执行前置写入，再模拟末尾失败。
            assertEquals(1L, count("SELECT COUNT(*) FROM payments p JOIN orders o ON o.id=p.order_id WHERE o.user_id=?"));
            assertEquals(2L, count("SELECT COUNT(*) FROM game_entitlements WHERE user_id=?"));
            assertEquals(2L, count("SELECT COUNT(*) FROM activity_logs WHERE user_id=? AND action_type=1"));
            assertEquals(1L, count("SELECT COUNT(*) FROM orders WHERE user_id=? AND status=1"));
            assertEquals(0L, count("SELECT COUNT(*) FROM cart_items WHERE user_id=?"));
            assertEquals(0L, count("SELECT COUNT(*) FROM wishlist_items WHERE user_id=?"));
            throw new DataAccessResourceFailureException("test enqueue failure");
        }).when(target).enqueue(anyLong(), anyString(), any(EmailContentVO.class));

        assertEquals(ErrorCode.SERVICE_UNAVAILABLE,
            assertThrows(BusinessException.class, () -> payments.pay(uid, no)).errorCode());
        var order = query.detail(uid, no);
        assertEquals(OrderStatus.PENDING, order.status());
        assertTrue(order.payable());
        assertNull(order.payment());
        assertPaidEffects(0L);
        assertEquals(2L, count("SELECT COUNT(*) FROM cart_items WHERE user_id=?"));
        assertEquals(2L, count("SELECT COUNT(*) FROM wishlist_items WHERE user_id=?"));
    }

    private long count(String sql) {
        return db.queryForObject(sql, Long.class, uid);
    }

    private void assertPaidEffects(long expected) {
        assertEquals(expected, count("SELECT COUNT(*) FROM payments p JOIN orders o ON o.id=p.order_id WHERE o.user_id=?"));
        assertEquals(expected, count("SELECT COUNT(*) FROM game_entitlements WHERE user_id=?"));
        assertEquals(expected, count("SELECT COUNT(*) FROM activity_logs WHERE user_id=? AND action_type=1"));
        assertEquals(expected, count("SELECT COUNT(*) FROM email_tasks e JOIN orders o ON e.order_id=o.id WHERE o.user_id=?"));
    }

    private static Optional<ErrorCode> rejectionOf(Runnable action) {
        try {
            action.run();
            return Optional.empty();
        } catch (BusinessException e) {
            return Optional.of(e.errorCode());
        }
    }

    private static <T> List<T> concurrently(Callable<T> first, Callable<T> second) throws Exception {
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var firstResult = pool.submit(() -> runAfterSignal(first, ready, start));
            var secondResult = pool.submit(() -> runAfterSignal(second, ready, start));
            boolean bothReady = ready.await(10, TimeUnit.SECONDS);
            start.countDown();
            assertTrue(bothReady, "both transactions should be ready");
            return List.of(firstResult.get(30, TimeUnit.SECONDS), secondResult.get(30, TimeUnit.SECONDS));
        }
    }

    private static <T> T runAfterSignal(Callable<T> action, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        assertTrue(start.await(10, TimeUnit.SECONDS), "start signal timed out");
        return action.call();
    }
}
