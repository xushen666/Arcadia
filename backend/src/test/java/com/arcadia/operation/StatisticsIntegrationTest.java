package com.arcadia.operation;
import com.arcadia.operation.dto.*;
import com.arcadia.operation.service.*;
import com.arcadia.operation.enums.ActivityType;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
// AI 辅助生成（S4.6）：真实 MySQL，历史完成时间和当前分类口径、零值、游客日志。
@SpringBootTest @ActiveProfiles("test")
class StatisticsIntegrationTest {
    @Autowired JdbcTemplate db;@Autowired StatisticsService stats;@Autowired ActivityLogService logs;
    private Long uid,gid,t1,t2;
    private final List<Long> orders=new ArrayList<>();
    private String prefix;
    @BeforeEach void setup(){
        assertEquals("arcadia_test",db.queryForObject("SELECT DATABASE()",String.class));
        prefix="stats_"+UUID.randomUUID().toString().replace("-","").substring(0,20);
        db.update("INSERT INTO users(username,email,password_hash,nickname,role,status,auth_version,created_at,updated_at) VALUES(?,?,?,?,0,1,1,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",prefix,prefix+"@example.invalid","test-only-unused-hash",prefix);
        uid=db.queryForObject("SELECT id FROM users WHERE username=?",Long.class,prefix);
        db.update("INSERT INTO games(name,original_price,status,created_at,updated_at) VALUES(?,100.00,2,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6))",prefix);
        gid=db.queryForObject("SELECT id FROM games WHERE name=?",Long.class,prefix);
        t1=term(prefix+"a");t2=term(prefix+"b");db.update("INSERT INTO game_terms(game_id,term_id) VALUES(?,?),(?,?)",gid,t1,gid,t2);
    }
    private Long term(String name){db.update("INSERT INTO taxonomy_terms(name,type,sort_order,created_at) VALUES(?,0,0,UTC_TIMESTAMP(6))",name);return db.queryForObject("SELECT id FROM taxonomy_terms WHERE name=? AND type=0",Long.class,name);}
    private Long order(LocalDateTime at,String amount,int status){
        String key=UUID.randomUUID().toString().replace("-",""),no="ARC"+key;
        db.update("INSERT INTO orders(order_no,user_id,request_id,total_amount,status,created_at,expires_at,completed_at) VALUES(?,?,?,?,?,?,?,?)",no,uid,key,new BigDecimal(amount),status,at.minusMinutes(1),at.plusMinutes(29),status==1?at:null);
        Long oid=db.queryForObject("SELECT id FROM orders WHERE order_no=?",Long.class,no);orders.add(oid);
        db.update("INSERT INTO order_items(order_id,game_id,game_name,original_price,final_price) VALUES(?,?,?,100.00,?)",oid,gid,prefix,new BigDecimal(amount));
        return db.queryForObject("SELECT id FROM order_items WHERE order_id=?",Long.class,oid);
    }
    @AfterEach void cleanup(){
        if(gid!=null){db.update("DELETE FROM activity_logs WHERE game_id=?",gid);db.update("DELETE FROM game_terms WHERE game_id=?",gid);}
        for(long oid:orders){db.update("DELETE FROM order_items WHERE order_id=?",oid);db.update("DELETE FROM orders WHERE id=?",oid);}
        if(t1!=null)db.update("DELETE FROM taxonomy_terms WHERE id=?",t1);if(t2!=null)db.update("DELETE FROM taxonomy_terms WHERE id=?",t2);
        if(gid!=null)db.update("DELETE FROM games WHERE id=?",gid);if(uid!=null)db.update("DELETE FROM users WHERE id=?",uid);
    }
    @Test void exactUtcBoundariesAndCompletedOnlyStatistics(){
        var range=ReportRangeDTO.parse("2024-03-10","2024-03-12","America/New_York");
        var baseline=stats.overview(range);
        Long line=order(range.startUtc(),"20.50",1);
        order(range.startUtc().plusHours(1),"0.00",1);
        order(range.startUtc().plusHours(2),"90.00",0);
        order(range.endUtc(),"99.00",1);
        db.update("INSERT INTO activity_logs(user_id,game_id,action_type,order_item_id,created_at) VALUES(NULL,?,0,NULL,?),(?, ?,0,NULL,?),(?, ?,1,?,?),(NULL,?,0,NULL,?)",gid,range.startUtc(),uid,gid,range.startUtc(),uid,gid,line,range.startUtc(),gid,range.endUtc());
        var overview=stats.overview(range);
        assertEquals(baseline.completedOrders()+2,overview.completedOrders());assertEquals(baseline.gamesSold()+2,overview.gamesSold());
        assertEquals(0,new BigDecimal(overview.simulatedRevenue()).subtract(new BigDecimal(baseline.simulatedRevenue())).compareTo(new BigDecimal("20.50")));
        var report=stats.sales(new ReportQueryDTO(range,50));assertEquals(2,report.trend().size());
        var game=report.gameRanking().stream().filter(g->g.gameId().equals(gid.toString())).findFirst().orElseThrow();
        assertEquals(2,game.gamesSold());assertEquals("20.50",game.simulatedRevenue());
        assertEquals(2,report.categorySales().stream().filter(c->Set.of(t1.toString(),t2.toString()).contains(c.categoryId())).count());
        var browse=stats.browse(new ReportQueryDTO(range,50)).ranking().stream().filter(g->g.gameId().equals(gid.toString())).findFirst().orElseThrow();assertEquals(2,browse.viewCount());
        var guest=logs.list(new ActivityLogQueryDTO(null,gid,ActivityType.VIEW,range.startUtc(),range.endUtc(),1,20));
        assertEquals(2,guest.total());assertTrue(guest.items().stream().anyMatch(x->x.userId()==null&&x.username()==null&&x.orderNo()==null));
    }
}
