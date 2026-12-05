package com.arcadia.catalog.cache;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.infrastructure.redis.RedisKey;
import java.time.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
// AI 辅助生成（S4.2）：只缓存公开 DTO；Redis 故障回源，提交后失效。
@Component
public class CatalogCache {
    private static final Logger log=LoggerFactory.getLogger(CatalogCache.class);
    private final StringRedisTemplate redis;
    private final JsonMapper mapper;
    public CatalogCache(StringRedisTemplate redis,JsonMapper mapper){this.redis=redis;this.mapper=mapper;}
    public <T> T get(String key,Class<T> type){
        try{String json=redis.opsForValue().get(key);return json==null?null:mapper.readValue(json,type);}
        catch(Exception e){log.warn("Catalog cache read failed key={} type={}",key,e.getClass().getSimpleName());return null;}
    }
    public void put(String key,Object value,LocalDateTime snapshot,LocalDateTime boundary,Duration max){
        LocalDateTime deadline=snapshot.plus(max);
        if(boundary!=null && boundary.isBefore(deadline))deadline=boundary;
        long ms=Duration.between(ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc()),deadline).toMillis();
        if(ms<=0)return;
        try{redis.opsForValue().set(key,mapper.writeValueAsString(value),Duration.ofMillis(ms));}
        catch(Exception e){log.warn("Catalog cache write failed key={} type={}",key,e.getClass().getSimpleName());}
    }
    public void invalidateAfterCommit(Collection<Long> ids){
        List<String> keys=new ArrayList<>();
        keys.add(RedisKey.homeCache());
        ids.stream().distinct().map(RedisKey::gameDetailCache).forEach(keys::add);
        Runnable invalidate=()->{try{redis.delete(keys);}catch(Exception e){log.warn("Catalog cache invalidation failed type={}",e.getClass().getSimpleName());}};
        if(TransactionSynchronizationManager.isSynchronizationActive()){
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
                @Override public void afterCommit(){invalidate.run();}
            });
        }else invalidate.run();
    }
    public void invalidateAfterCommit(long id){invalidateAfterCommit(List.of(id));}
}
