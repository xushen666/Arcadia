package com.arcadia.trade;
import com.arcadia.trade.service.*;
import com.arcadia.trade.dto.*;
import com.arcadia.trade.enums.*;
import com.arcadia.trade.vo.*;
import com.arcadia.library.service.*;
import com.arcadia.common.exception.*;
import com.arcadia.infrastructure.redis.RedisKey;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.util.*;
import java.util.concurrent.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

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
    private Long uid,gid;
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
        if(uid!=null)redis.delete(RedisKey.homeCache());
    }
    private CreateOrderDTO body(String price){return new CreateOrderDTO(List.of(new ConfirmedItemDTO(gid.toString(),price)));}
    private String key(){return UUID.randomUUID().toString();}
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
}
