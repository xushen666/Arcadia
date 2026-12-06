package com.arcadia.notification;
import com.arcadia.notification.entity.EmailTask;
import com.arcadia.notification.service.EmailSendService;
import com.arcadia.notification.service.EmailTaskService;
import com.arcadia.notification.vo.EmailContentVO;
import com.arcadia.notification.enums.EmailStatus;
import com.arcadia.common.exception.*;
import com.arcadia.infrastructure.redis.RedisKey;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

// AI 辅助生成（S4.5）：真实隔离 MySQL/Redis，手动领取与恢复，不触发 SMTP。
@SpringBootTest @ActiveProfiles("test")
class EmailTaskIntegrationTest {
    @Autowired JdbcTemplate db;@Autowired Environment env;@Autowired StringRedisTemplate redis;@Autowired TransactionTemplate tx;@Autowired EmailTaskService tasks;
    @Autowired EmailSendService sender;
    private Long uid,oid,tid;
    @BeforeEach void setup(){
        assertEquals("arcadia_test",db.queryForObject("SELECT DATABASE()",String.class));
        assertTrue(env.getProperty("spring.data.redis.database",Integer.class,0)>0);
        String key=UUID.randomUUID().toString().replace("-",""),name="mail_"+key.substring(0,20),no="ARC"+key;
        db.update("INSERT INTO users(username,email,password_hash,nickname,role,status,auth_version,created_at,updated_at) VALUES(?,?,?,?,0,1,1,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",name,name+"@example.invalid","test-only-unused-hash",name);
        uid=db.queryForObject("SELECT id FROM users WHERE username=?",Long.class,name);
        db.update("INSERT INTO orders(order_no,user_id,request_id,total_amount,status,created_at,expires_at,completed_at) VALUES(?,?,?,0.00,1,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6)+INTERVAL 30 MINUTE,UTC_TIMESTAMP(6))",no,uid,key);
        oid=db.queryForObject("SELECT id FROM orders WHERE order_no=?",Long.class,no);
        tx.executeWithoutResult(s->tasks.enqueue(oid,name+"@example.invalid",new EmailContentVO(no,List.of("测试游戏"),"0.00",Instant.now())));
        tid=db.queryForObject("SELECT id FROM email_tasks WHERE order_id=?",Long.class,oid);
    }
    @AfterEach void cleanup(){
        if(tid!=null){db.update("DELETE FROM email_tasks WHERE id=?",tid);redis.delete(RedisKey.emailRetryTask(tid));}
        if(oid!=null)db.update("DELETE FROM orders WHERE id=?",oid);
        if(uid!=null){db.update("DELETE FROM users WHERE id=?",uid);redis.delete(RedisKey.emailRetryAdmin(uid));}
    }
    private void makeDue(){db.update("UPDATE email_tasks SET next_retry_at=UTC_TIMESTAMP(6)-INTERVAL 1 SECOND WHERE id=? AND status=0",tid);}
    private EmailTask claim(){return tasks.claim(tid,recipient->0);}
    @Test void fourClaimsThenFailedAndManualRetryStartsNewCycle(){
        for(int attempt=0;attempt<=3;attempt++){
            makeDue();var claim=claim();assertNotNull(claim);assertEquals(attempt,claim.getRetryCount());
            assertNull(claim());
            assertTrue(tasks.failed(tid,claim.getClaimToken(),"SMTP_TEMPORARY_FAILURE",false));
            assertFalse(tasks.sent(tid,claim.getClaimToken()));
        }
        var failed=tasks.detail(tid);assertEquals(EmailStatus.FAILED,failed.status());assertEquals(3,failed.retryCount());
        var reset=tasks.retry(tid,uid);assertEquals(EmailStatus.PENDING,reset.status());assertEquals(0,reset.retryCount());assertNull(reset.lastError());
        var claim=claim();assertNotNull(claim);assertEquals(0,claim.getRetryCount());
        assertTrue(tasks.sent(tid,claim.getClaimToken()));assertEquals(EmailStatus.SENT,tasks.detail(tid).status());
        assertEquals(ErrorCode.EMAIL_TASK_STATE_CONFLICT,assertThrows(BusinessException.class,()->tasks.retry(tid,uid)).errorCode());
    }
    @Test void leaseExpiryAndBudgetDelayPreserveRetryAccounting(){
        assertNull(tasks.claim(tid,recipient->60));assertNull(claim());assertNull(tasks.detail(tid).lastError());assertEquals(0,tasks.detail(tid).retryCount());
        makeDue();var first=claim();assertNotNull(first);assertEquals(0,first.getRetryCount());
        db.update("UPDATE email_tasks SET lease_until=UTC_TIMESTAMP(6)-INTERVAL 1 SECOND WHERE id=?",tid);
        assertFalse(tasks.sent(tid,first.getClaimToken()));
        tasks.recoverExpired();assertEquals(EmailStatus.PENDING,tasks.detail(tid).status());assertEquals("LEASE_EXPIRED",tasks.detail(tid).lastError());
        makeDue();var second=claim();assertEquals(1,second.getRetryCount());assertFalse(tasks.sent(tid,first.getClaimToken()));
        assertTrue(tasks.sent(tid,second.getClaimToken()));
    }

    // AI 辅助修订：两个独立事务只能为同一项到期任务扣一次预算。
    @Test void concurrentClaimsReserveBudgetOnlyOnce() throws Exception {
        makeDue();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger reservations = new AtomicInteger();
        Callable<EmailTask> attempt = () -> {
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start latch timed out");
            return tasks.claim(tid, recipient -> {
                reservations.incrementAndGet();
                return 0;
            });
        };
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(attempt);
            var second = workers.submit(attempt);
            try {
                assertTrue(ready.await(10, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }
            assertNotEquals(first.get(10, TimeUnit.SECONDS) == null, second.get(10, TimeUnit.SECONDS) == null);
        }
        assertEquals(1,reservations.get());
        assertEquals(EmailStatus.SENDING,tasks.detail(tid).status());
        assertEquals(0,tasks.detail(tid).retryCount());
    }

    // AI 辅助补验（S5.2）：执行真实 Lua，预算耗尽时只延期，保留首次领取标志。
    @Test
    void realRedisBudgetsLimitRecipientAndGlobalSends() throws Exception {
        String globalKey = RedisKey.emailSendGlobal();
        assertFalse(redis.hasKey(globalKey), "邮件预算测试要求未被调度器使用的隔离 Redis DB");
        var fixtureKeys = new ArrayList<String>();
        fixtureKeys.add(globalKey);
        String address = tasks.detail(tid).recipient();
        try {
            fixtureKeys.add(budgetKey(address));
            assertEquals(0, sender.reserveBudget(address));
            assertEquals(0, sender.reserveBudget(address.toUpperCase(Locale.ROOT)));
            assertNull(tasks.claim(tid, sender::reserveBudget));
            assertEquals("2", redis.opsForValue().get(globalKey));
            assertEquals(EmailStatus.PENDING, tasks.detail(tid).status());
            assertEquals(0, tasks.detail(tid).retryCount());
            assertNull(tasks.detail(tid).lastError());

            for (int i = 2; i < 20; i++) {
                String another = i + "-" + address;
                fixtureKeys.add(budgetKey(another));
                assertEquals(0, sender.reserveBudget(another));
            }
            assertTrue(sender.reserveBudget("over-" + address) > 0);
            assertEquals("20", redis.opsForValue().get(globalKey));
        } finally {
            redis.delete(fixtureKeys);
        }
    }

    private String budgetKey(String address) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(address.getBytes(StandardCharsets.UTF_8));
        return RedisKey.emailSendRecipient(HexFormat.of().formatHex(digest));
    }
}
