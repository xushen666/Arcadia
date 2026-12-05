package com.arcadia.catalog.cache;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.infrastructure.redis.RedisKey;
import java.time.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
// AI 辅助生成（S4.2）：只缓存公开 DTO；Redis 故障回源，提交后失效。
@Component
public class CatalogCache {
    public static final Duration HOME_TTL=Duration.ofMinutes(2);
    public static final Duration DETAIL_TTL=Duration.ofMinutes(5);
    private static final Logger log=LoggerFactory.getLogger(CatalogCache.class);
    // AI 辅助修订：失效版本与缓存数据分开过期，旧读取不得在失效后回填。
    private static final DefaultRedisScript<Long> REFILL=new DefaultRedisScript<>("""
        local time=redis.call('TIME')
        local now=tonumber(time[1])*1000 + math.floor(tonumber(time[2])/1000)
        if tonumber(ARGV[3])<=now or (redis.call('GET',KEYS[2]) or '')~=ARGV[1] then return 0 end
        redis.call('SET',KEYS[1],ARGV[2],'PXAT',ARGV[3])
        return 1
        """,Long.class);
    private static final DefaultRedisScript<Long> INVALIDATE=new DefaultRedisScript<>("""
        for i=1,#KEYS,2 do
            redis.call('SET',KEYS[i+1],ARGV[1],'PX',ARGV[2])
            redis.call('DEL',KEYS[i])
        end
        return 1
        """,Long.class);
    private final StringRedisTemplate redis;
    private final JsonMapper mapper;
    public CatalogCache(StringRedisTemplate redis,JsonMapper mapper){this.redis=redis;this.mapper=mapper;}
    public record Read<T>(T value,String revision) {}

    private static String revisionKey(String key){return key+":revision";}

    public <T> Read<T> get(String key,Class<T> type){
        try{
            List<String> values=redis.opsForValue().multiGet(List.of(key,revisionKey(key)));
            if(values==null)return new Read<>(null,null);
            String json=values.get(0),revision=values.get(1);
            return new Read<>(json==null?null:mapper.readValue(json,type),revision==null?"":revision);
        }catch(RuntimeException e){
            log.warn("Catalog cache read failed key={} type={}",key,e.getClass().getSimpleName());
            return new Read<>(null,null);
        }
    }
    public void put(String key,String revision,Object value,LocalDateTime snapshot,LocalDateTime boundary,Duration max){
        if(revision==null)return;
        LocalDateTime deadline=snapshot.plus(max);
        if(boundary!=null && boundary.isBefore(deadline))deadline=boundary;
        long deadlineMs=ApiParamSupport.toInstant(deadline).toEpochMilli();
        try{
            redis.execute(REFILL,List.of(key,revisionKey(key)),revision,mapper.writeValueAsString(value),Long.toString(deadlineMs));
        }catch(RuntimeException e){log.warn("Catalog cache write failed key={} type={}",key,e.getClass().getSimpleName());}
    }
    public void invalidateAfterCommit(Collection<Long> ids){
        List<String> keys=new ArrayList<>();
        keys.add(RedisKey.homeCache());
        keys.add(revisionKey(RedisKey.homeCache()));
        ids.stream().distinct().map(RedisKey::gameDetailCache).forEach(key->{
            keys.add(key);
            keys.add(revisionKey(key));
        });
        Runnable invalidate=()->{
            try{
                redis.execute(INVALIDATE,keys,UUID.randomUUID().toString(),Long.toString(DETAIL_TTL.toMillis()));
            }catch(RuntimeException e){log.warn("Catalog cache invalidation failed type={}",e.getClass().getSimpleName());}
        };
        if(TransactionSynchronizationManager.isSynchronizationActive()){
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
                @Override public void afterCommit(){invalidate.run();}
            });
        }else invalidate.run();
    }
    public void invalidateAfterCommit(long id){invalidateAfterCommit(List.of(id));}
}
