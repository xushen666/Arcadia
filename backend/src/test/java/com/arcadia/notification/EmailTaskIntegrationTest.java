package com.arcadia.notification;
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
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

// AI 辅助生成（S4.5）：真实隔离 MySQL/Redis，手动领取与恢复，不触发 SMTP。
@SpringBootTest @ActiveProfiles("test")
class EmailTaskIntegrationTest {
    @Autowired JdbcTemplate db;@Autowired Environment env;@Autowired StringRedisTemplate redis;@Autowired TransactionTemplate tx;@Autowired EmailTaskService tasks;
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
    @Test void fourClaimsThenFailedAndManualRetryStartsNewCycle(){
        for(int attempt=0;attempt<=3;attempt++){
            makeDue();var claim=tasks.claim(tid);assertNotNull(claim);assertEquals(attempt,claim.getRetryCount());
            assertNull(tasks.claim(tid));
            assertTrue(tasks.failed(tid,claim.getClaimToken(),"SMTP_TEMPORARY_FAILURE",false));
            assertFalse(tasks.sent(tid,claim.getClaimToken()));
        }
        var failed=tasks.detail(tid);assertEquals(EmailStatus.FAILED,failed.status());assertEquals(3,failed.retryCount());
        var reset=tasks.retry(tid,uid);assertEquals(EmailStatus.PENDING,reset.status());assertEquals(0,reset.retryCount());assertNull(reset.lastError());
        var claim=tasks.claim(tid);assertNotNull(claim);assertEquals(0,claim.getRetryCount());
        assertTrue(tasks.sent(tid,claim.getClaimToken()));assertEquals(EmailStatus.SENT,tasks.detail(tid).status());
        assertEquals(ErrorCode.EMAIL_TASK_STATE_CONFLICT,assertThrows(BusinessException.class,()->tasks.retry(tid,uid)).errorCode());
    }
    @Test void leaseExpiryAndBudgetDelayPreserveRetryAccounting(){
        tasks.defer(tid,60);assertNull(tasks.claim(tid));assertNull(tasks.detail(tid).lastError());assertEquals(0,tasks.detail(tid).retryCount());
        makeDue();var first=tasks.claim(tid);assertNotNull(first);assertEquals(0,first.getRetryCount());
        db.update("UPDATE email_tasks SET lease_until=UTC_TIMESTAMP(6)-INTERVAL 1 SECOND WHERE id=?",tid);
        assertFalse(tasks.sent(tid,first.getClaimToken()));
        tasks.recoverExpired();assertEquals(EmailStatus.PENDING,tasks.detail(tid).status());assertEquals("LEASE_EXPIRED",tasks.detail(tid).lastError());
        makeDue();var second=tasks.claim(tid);assertEquals(1,second.getRetryCount());assertFalse(tasks.sent(tid,first.getClaimToken()));
        assertTrue(tasks.sent(tid,second.getClaimToken()));
    }
}
