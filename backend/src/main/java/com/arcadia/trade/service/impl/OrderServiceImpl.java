package com.arcadia.trade.service.impl;
// AI 辅助生成（S4.4）。
import java.time.*;
import java.math.*;
import java.util.*;
import com.arcadia.trade.dto.*;
import com.arcadia.trade.vo.*;
import com.arcadia.trade.entity.*;
import com.arcadia.trade.enums.*;
import com.arcadia.common.result.PageResult;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.*;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
import static com.arcadia.common.web.ApiParamSupport.toInstant;
import com.arcadia.trade.service.*;
import com.arcadia.trade.mapper.*;
import com.arcadia.catalog.service.*;
import com.arcadia.catalog.entity.Game;
import com.arcadia.catalog.enums.GameStatus;
import com.arcadia.library.service.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.TransactionException;
import org.springframework.beans.factory.annotation.Value;
import com.arcadia.infrastructure.redis.*;
import org.slf4j.LoggerFactory;
@Service public class OrderServiceImpl implements OrderService {
    private final OrderMapper orders;private final OrderItemMapper items;private final CheckoutService checkout;private final OrderQueryService query;private final TransactionTemplate tx;private final RateLimiter limiter;private final long maxOrders;
    public OrderServiceImpl(OrderMapper orders,OrderItemMapper items,CheckoutService checkout,OrderQueryService query,TransactionTemplate tx,RateLimiter limiter,@Value("${arcadia.trade.max-new-orders-per-window:20}") long maxOrders){this.orders=orders;this.items=items;this.checkout=checkout;this.query=query;this.tx=tx;this.limiter=limiter;this.maxOrders=Math.max(1,maxOrders);}
    private SortedMap<Long,String> confirmed(CreateOrderDTO dto){
        if(dto==null||dto.items()==null||dto.items().isEmpty()||dto.items().size()>50)throw error(ErrorCode.INVALID_PARAMETER);
        SortedMap<Long,String> out=new TreeMap<>();
        for(var i:dto.items()){if(i==null)throw error(ErrorCode.INVALID_PARAMETER);long id=ApiParamSupport.parseId(i.gameId(),"gameId");if(out.put(id,money(money(i.confirmedPrice(),"confirmedPrice")))!=null)throw error(ErrorCode.INVALID_PARAMETER);}return out;
    }
    private Created replay(Order o,Map<Long,String> confirmed){
        Map<Long,String> stored=new TreeMap<>();for(var i:items.lines(o.getId()))stored.put(i.getGameId(),money(i.getFinalPrice()));
        if(!stored.equals(confirmed))throw error(ErrorCode.IDEMPOTENCY_CONFLICT);return new Created(query.view(o),true);
    }
    @Override public Created create(long uid,String key,CreateOrderDTO dto){
        if(key==null||!key.matches("[a-z0-9_-]{1,64}"))throw ApiParamSupport.invalidField("Idempotency-Key","必须为小写 ASCII 幂等键");
        var confirmed=confirmed(dto);
        // 已存在的合法请求先重放，不受新建限流阻塞。
        Created existing=tx.execute(s->{Order o=orders.byRequest(uid,key);return o==null?null:replay(o,confirmed);});
        if(existing!=null)return existing;
        limiter.incrementAndCheck(RedisKey.orderLimit(uid),maxOrders,Duration.ofMinutes(15),ErrorCode.SERVICE_UNAVAILABLE);
        try{
            return tx.execute(s->{
                // 此处不先做普通快照读取：商品/促销/权益采用锁定当前读。
                QuoteVO q=checkout.lockedQuote(uid,List.copyOf(confirmed.keySet()));
                for(var line:q.items())if(!line.finalPrice().equals(confirmed.get(Long.parseLong(line.gameId()))))throw new BusinessException(ErrorCode.PRICE_CHANGED,q);
                Order o=new Order();o.setOrderNo("ARC"+UUID.randomUUID().toString().replace("-",""));o.setUserId(uid);o.setRequestId(key);o.setTotalAmount(new BigDecimal(q.totalAmount()));o.setStatus(0);o.setCreatedAt(now());o.setExpiresAt(o.getCreatedAt().plusMinutes(30));orders.insert(o);
                for(var line:q.items()){OrderItem item=new OrderItem();item.setOrderId(o.getId());item.setGameId(Long.parseLong(line.gameId()));item.setGameName(line.gameName());item.setOriginalPrice(new BigDecimal(line.originalPrice()));item.setFinalPrice(new BigDecimal(line.finalPrice()));items.insert(item);}
                return new Created(query.view(o),false);
            });
        }catch(DuplicateKeyException ex){
            // 失败事务已经回滚；仅当目标幂等记录实际存在才进入重放。
            Created result=tx.execute(s->{Order o=orders.byRequest(uid,key);return o==null?null:replay(o,confirmed);});if(result!=null)return result;throw ex;
        }catch(BusinessException ex){
            // 并发重放可能在等待商品锁期间遇到改价或授权，仍优先返回既有幂等订单。
            Created result=tx.execute(s->{Order o=orders.byRequest(uid,key);return o==null?null:replay(o,confirmed);});if(result!=null)return result;throw ex;
        }catch(DataAccessException|TransactionException ex){throw error(ErrorCode.SERVICE_UNAVAILABLE);}
    }
    @Override public OrderDetailVO cancel(long uid,String no){return tx.execute(s->{Order o=orders.lock(no);if(o==null||o.getUserId()!=uid)throw error(ErrorCode.ORDER_NOT_FOUND);if(o.getStatus()==1)throw error(ErrorCode.ORDER_STATE_CONFLICT);if(o.getStatus()==0){o.setStatus(2);o.setCancelledAt(now());orders.updateById(o);}return query.view(o);});}
    @Override public void expireBatch(){
        for(String no:orders.expired(now()))try{tx.executeWithoutResult(s->{Order o=orders.lock(no);if(o!=null&&o.getStatus()==0&&!now().isBefore(o.getExpiresAt())){o.setStatus(2);o.setCancelledAt(now());orders.updateById(o);}});}catch(RuntimeException e){LoggerFactory.getLogger(getClass()).warn("Order expiration failed no={} type={}",no,e.getClass().getSimpleName());}
    }
}
