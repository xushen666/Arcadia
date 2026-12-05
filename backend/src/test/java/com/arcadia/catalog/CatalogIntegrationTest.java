package com.arcadia.catalog;

import com.arcadia.catalog.dto.CreatePromotionDTO;
import com.arcadia.catalog.entity.Game;
import com.arcadia.catalog.mapper.GameMapper;
import com.arcadia.catalog.service.GamePriceService;
import com.arcadia.catalog.service.PromotionService;
import com.arcadia.catalog.service.impl.CatalogRules;
import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.infrastructure.redis.RedisKey;
import com.arcadia.infrastructure.storage.FileStorageService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.core.env.Environment;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// AI 辅助生成（S4.2）：真实独立 MySQL/Redis、模拟 OSS；管理员认证使用 Spring Security 测试身份。
// 不删除整表或清空 Redis，只清理本测试生成的目录数据；真实 JWT/浏览器/OSS 另行验收。
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles="ADMIN")
class CatalogIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JsonMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired Environment environment;
    @Autowired StringRedisTemplate redis;
    @Autowired GameMapper games;
    @Autowired GamePriceService price;
    @Autowired PromotionService promotions;
    @MockitoBean FileStorageService storage;
    private final List<Long> gameIds=new ArrayList<>(), termIds=new ArrayList<>();
    private boolean isolated;
    private final String prefix="catalog_test_"+UUID.randomUUID().toString().substring(0,8);

    @BeforeEach void fixtures(){
        assertEquals("arcadia_test",jdbc.queryForObject("SELECT DATABASE()",String.class),"仅在隔离测试库运行");
        assertTrue(environment.getProperty("spring.data.redis.database",Integer.class,0)>0,"禁止使用 Redis DB 0 执行测试");
        isolated=true;
        when(storage.generateGameMediaKey(anyLong(),anyString(),anyString())).thenAnswer(i->"test-only/games/"+i.getArgument(0)+"/"+UUID.randomUUID()+"."+i.getArgument(2));
        when(storage.resolveUrl(anyString())).thenAnswer(i->"https://test-oss.arcadia.invalid/"+i.getArgument(0));
        when(storage.delete(anyString())).thenReturn(true);
        clearCache(RedisKey.homeCache());
    }
    @AfterEach void cleanup(){
        if(!isolated)return;
        for(long id:gameIds){
            jdbc.update("DELETE FROM activity_logs WHERE game_id=?",id);
            jdbc.update("DELETE FROM promotions WHERE game_id=?",id);
            jdbc.update("DELETE FROM game_media WHERE game_id=?",id);
            jdbc.update("DELETE FROM game_terms WHERE game_id=?",id);
            jdbc.update("DELETE FROM games WHERE id=?",id);
            clearCache(RedisKey.gameDetailCache(id));
        }
        for(long id:termIds)jdbc.update("DELETE FROM taxonomy_terms WHERE id=?",id);
        clearCache(RedisKey.homeCache());
    }
    private void clearCache(String key){redis.delete(List.of(key,key+":revision"));}
    private String json(Object value){return mapper.writeValueAsString(value);}
    private String id(MvcResult result)throws Exception{return mapper.readTree(result.getResponse().getContentAsString()).path("data").path("id").asString();}
    private String game()throws Exception{
        String id=id(mvc.perform(post("/api/v1/admin/games").contentType(MediaType.APPLICATION_JSON)
            .content(json(Map.of("name",prefix,"originalPrice","100.00","shortDescription","测试简介","featuredSort",1))))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.data.status").value("DRAFT")).andReturn());
        gameIds.add(Long.parseLong(id));return id;
    }
    private String term(String type,String suffix)throws Exception{
        String id=id(mvc.perform(post("/api/v1/admin/taxonomy").contentType(MediaType.APPLICATION_JSON)
            .content(json(Map.of("name",prefix+suffix,"type",type,"sortOrder",0))))
            .andExpect(status().isCreated()).andReturn());
        termIds.add(Long.parseLong(id));return id;
    }
    private byte[] png()throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();ImageIO.write(new BufferedImage(32,32,BufferedImage.TYPE_INT_RGB),"png",out);return out.toByteArray();
    }
    private String media(String gameId,String type,int position)throws Exception{
        return id(mvc.perform(multipart("/api/v1/admin/games/"+gameId+"/media")
            .file(new MockMultipartFile("file","test.png","image/png",png()))
            .param("mediaType",type).param("sortOrder",String.valueOf(position)))
            .andExpect(status().isCreated()).andReturn());
    }

    @Test
    void mysqlEnforcesTermAndMediaUniqueness() throws Exception {
        String gameId = game();
        String categoryId = term("CATEGORY", "_same");
        assertNotEquals(categoryId, term("TAG", "_same"));
        assertThrows(DuplicateKeyException.class, () -> jdbc.update(
            "INSERT INTO taxonomy_terms (name,type,sort_order,created_at) SELECT name,type,sort_order,created_at FROM taxonomy_terms WHERE id=?",
            Long.parseLong(categoryId)));

        long gameKey = Long.parseLong(gameId);
        long categoryKey = Long.parseLong(categoryId);
        String relation = "INSERT INTO game_terms (game_id,term_id) VALUES (?,?)";
        assertEquals(1, jdbc.update(relation, gameKey, categoryKey));
        assertThrows(DuplicateKeyException.class, () -> jdbc.update(relation, gameKey, categoryKey));

        String cover = media(gameId, "COVER", 0);
        assertThrows(DuplicateKeyException.class, () -> jdbc.update(
            "INSERT INTO game_media (game_id,media_type,object_key,sort_order,created_at) SELECT game_id,media_type,?,sort_order,created_at FROM game_media WHERE id=?",
            prefix + "/other-cover.png", Long.parseLong(cover)));
    }

    @Test void catalogueLifecycleFiltersMediaAndViewLogs()throws Exception{
        String game=game(), admin="/api/v1/admin/games/"+game, publicUrl="/api/v1/games/"+game;
        mvc.perform(get(publicUrl).with(anonymous())).andExpect(status().isNotFound());
        mvc.perform(patch(admin+"/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ON_SALE\"}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REQUIRED_MEDIA_MISSING"));
        mvc.perform(patch(admin).contentType(MediaType.APPLICATION_JSON).content("{\"originalPrice\":12.5}"))
            .andExpect(status().isBadRequest());
        mvc.perform(patch(admin).contentType(MediaType.APPLICATION_JSON).content("{\"featuredSort\":null}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.featuredSort").isEmpty());
        mvc.perform(patch(admin).contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ON_SALE\"}"))
            .andExpect(status().isBadRequest());
        String category=term("CATEGORY","category"),category2=term("CATEGORY","category2"),tag=term("TAG","tag"),tag2=term("TAG","tag2");
        mvc.perform(get("/api/v1/taxonomy").param("type","TAG")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/taxonomy").param("keyword",prefix)).andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(4));
        mvc.perform(put(admin+"/terms").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("categoryIds",List.of(category),"tagIds",List.of(tag,tag2)))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.tags.length()").value(2));
        mvc.perform(patch("/api/v1/admin/taxonomy/"+tag).contentType(MediaType.APPLICATION_JSON).content(json(Map.of("sortOrder",2))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.gameCount").value(1));
        mvc.perform(delete("/api/v1/admin/taxonomy/"+tag)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TERM_IN_USE"));
        String cover=media(game,"COVER",0),s1=media(game,"SCREENSHOT",0),s2=media(game,"SCREENSHOT",1);
        mvc.perform(put(admin+"/media/order").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("mediaIds",List.of(s2,s1)))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(s2)).andExpect(jsonPath("$.data[0].sortOrder").value(0));
        mvc.perform(put(admin+"/media/order").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("mediaIds",List.of(s1,s1)))))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MEDIA_SET_CHANGED"));
        mvc.perform(multipart(admin+"/media/"+s1).file(new MockMultipartFile("file","test.png","image/png",png())).with(r->{r.setMethod("PUT");return r;}))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(s1));
        mvc.perform(delete(admin+"/media/"+s1)).andExpect(status().isOk());
        verify(storage,never()).delete(anyString()); // 旧对象访问期未确认，不直接删除
        mvc.perform(patch(admin+"/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ON_SALE\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ON_SALE"));
        mvc.perform(delete(admin+"/media/"+cover)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REQUIRED_MEDIA_MISSING"));
        mvc.perform(get("/api/v1/admin/games").param("keyword",prefix)).andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1));
        mvc.perform(get(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.data.media.length()").value(2));
        mvc.perform(get("/api/v1/games").with(anonymous()).param("keyword",prefix).param("categoryIds",category,category2).param("tagIds",tag,tag2).param("minPrice","100.00").param("maxPrice","100.00"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1)).andExpect(jsonPath("$.data.items[0].id").value(game));
        mvc.perform(get("/api/v1/games").with(anonymous()).param("categoryIds",tag)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/games").with(anonymous()).param("categoryIds",category+","+category2)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/games").with(anonymous()).param("freeOnly","1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/store/home").with(anonymous())).andExpect(status().isOk()).andExpect(jsonPath("$.data.popular").isArray());
        mvc.perform(get(publicUrl).with(anonymous())).andExpect(status().isOk()).andExpect(jsonPath("$.data.currentPrice").value("100.00"));
        assertNotNull(redis.opsForValue().get(RedisKey.gameDetailCache(Long.parseLong(game))));
        mvc.perform(get(publicUrl).with(anonymous())).andExpect(status().isOk());
        assertEquals(2L,jdbc.queryForObject("SELECT COUNT(*) FROM activity_logs WHERE game_id=? AND action_type=0 AND user_id IS NULL",Long.class,Long.parseLong(game)));
        mvc.perform(delete(admin)).andExpect(status().isConflict());
        mvc.perform(patch(admin+"/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"OFF_SALE\"}")).andExpect(status().isOk());
        assertNull(redis.opsForValue().get(RedisKey.gameDetailCache(Long.parseLong(game))));
        mvc.perform(delete(admin)).andExpect(status().isOk());
        mvc.perform(patch(admin).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"other\"}")).andExpect(status().isConflict());
        mvc.perform(put(admin+"/terms").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("categoryIds",List.of(category2),"tagIds",List.of())))).andExpect(status().isConflict());
        mvc.perform(put(admin+"/terms").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("categoryIds",List.of(),"tagIds",List.of())))).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/admin/taxonomy/"+tag)).andExpect(status().isOk());
        mvc.perform(get(publicUrl).with(anonymous())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/admin/games").with(anonymous())).andExpect(status().isUnauthorized());
    }

    private CreatePromotionDTO promotion(String gameId,Instant start,Instant end,String name){
        CreatePromotionDTO dto=new CreatePromotionDTO();dto.setGameId(gameId);dto.setName(name);dto.setSalePrice("50.00");dto.setStartAt(start.toString());dto.setEndAt(end.toString());dto.setEnabled(true);return dto;
    }

    // AI 辅助修订：控制一次读取跨过管理员提交，验证并发失效防回写。
    @Test void aReadStartedBeforeInvalidationCannotRefillTheOldPrice() throws Exception {
        String gameId = game();
        String admin = "/api/v1/admin/games/" + gameId;
        String detail = "/api/v1/games/" + gameId;
        media(gameId, "COVER", 0);
        mvc.perform(patch(admin + "/status").contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"ON_SALE\"}")).andExpect(status().isOk());

        CountDownLatch projecting = new CountDownLatch(1);
        CountDownLatch writeCommitted = new CountDownLatch(1);
        AtomicBoolean pauseOnce = new AtomicBoolean(true);
        when(storage.resolveUrl(startsWith("test-only/games/" + gameId + "/"))).thenAnswer(call -> {
            if (pauseOnce.getAndSet(false)) {
                projecting.countDown();
                assertTrue(writeCommitted.await(10, TimeUnit.SECONDS));
            }
            return "https://test-oss.arcadia.invalid/" + call.getArgument(0);
        });

        try (var workers = Executors.newSingleThreadExecutor()) {
            var first = workers.submit(() -> mvc.perform(get(detail).with(anonymous()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.currentPrice").value("100.00")));
            try {
                assertTrue(projecting.await(10, TimeUnit.SECONDS));
                mvc.perform(patch(admin).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"originalPrice\":\"80.00\"}")).andExpect(status().isOk());
            } finally {
                writeCommitted.countDown();
            }
            first.get(10, TimeUnit.SECONDS);
        }
        mvc.perform(get(detail).with(anonymous())).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.currentPrice").value("80.00"));
    }
    @Test void promotionsUseHalfOpenIntervalsAndSerializeConcurrentWrites()throws Exception{
        String gameId=game();long numeric=Long.parseLong(gameId);
        Instant start=Instant.now().plusSeconds(3600).truncatedTo(java.time.temporal.ChronoUnit.SECONDS), end=start.plusSeconds(3600);
        CountDownLatch begin=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)){
            List<Future<Boolean>> results=new ArrayList<>();
            for(int i=0;i<2;i++){
                int n=i;results.add(pool.submit(()->{
                    begin.await();
                    try{promotions.create(promotion(gameId,start,end,prefix+n));return true;}
                    catch(BusinessException e){assertEquals(ErrorCode.PROMOTION_OVERLAP,e.errorCode());return false;}
                }));
            }
            begin.countDown();int committed=0;
            for(Future<Boolean> result:results)if(result.get(15,TimeUnit.SECONDS))committed++;
            assertEquals(1,committed);
        }
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM promotions WHERE game_id=?",Long.class,numeric));
        String nextId=id(mvc.perform(post("/api/v1/admin/promotions").contentType(MediaType.APPLICATION_JSON)
            .content(json(Map.of("gameId",gameId,"name",prefix+"next","salePrice","25.00","startAt",end.toString(),"endAt",end.plusSeconds(3600).toString(),"enabled",true))))
            .andExpect(status().isCreated()).andReturn());
        mvc.perform(get("/api/v1/admin/promotions").param("gameId",gameId).param("phase","UPCOMING"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2));
        mvc.perform(patch("/api/v1/admin/games/"+gameId).contentType(MediaType.APPLICATION_JSON).content("{\"originalPrice\":\"40.00\"}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PROMOTION_PRICE_INVALID"));
        media(gameId,"COVER",0);
        mvc.perform(patch("/api/v1/admin/games/"+gameId+"/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ON_SALE\"}"))
            .andExpect(status().isOk());
        Game game=games.selectById(numeric);
        LocalDateTime starts=LocalDateTime.ofInstant(start,ZoneOffset.UTC),ends=LocalDateTime.ofInstant(end,ZoneOffset.UTC);
        assertNull(price.active(game,starts.minusNanos(1000)));
        assertEquals(new BigDecimal("50.00"),price.current(game,price.active(game,starts)));
        assertEquals(new BigDecimal("25.00"),price.current(game,price.active(game,ends)));
        mvc.perform(patch("/api/v1/admin/promotions/"+nextId).contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.phase").value("DISABLED"));
        assertNull(price.active(game,ends));
    }
}
