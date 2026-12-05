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
import com.arcadia.catalog.mapper.GameMapper;
@Service public class CheckoutServiceImpl implements CheckoutService{
    private final GameMapper mapper;private final GamePriceService prices;private final LibraryService library;
    public CheckoutServiceImpl(GameMapper mapper,GamePriceService prices,LibraryService library){this.mapper=mapper;this.prices=prices;this.library=library;}
    private static final BigDecimal MAX=new BigDecimal("9999999999.99");
    private void check(long uid,List<Game> games,List<Long> requested,boolean locked){
        List<PurchaseConflictVO> conflicts=new ArrayList<>();Map<Long,Game> byId=new HashMap<>();for(Game g:games)if(g!=null)byId.put(g.getId(),g);
        for(long id:requested){Game g=byId.get(id);String reason=g==null||g.getStatus()!=GameStatus.ON_SALE.code()?"GAME_UNAVAILABLE":(locked?library.ownedLocked(uid,id):library.owned(uid,id))?"GAME_ALREADY_OWNED":null;if(reason!=null)conflicts.add(new PurchaseConflictVO(Long.toString(id),reason));}
        if(!conflicts.isEmpty())throw new BusinessException(conflicts.stream().anyMatch(c->c.reason().equals("GAME_UNAVAILABLE"))?ErrorCode.GAME_UNAVAILABLE:ErrorCode.GAME_ALREADY_OWNED,new PurchaseConflictsVO(conflicts));
    }
    @Override @Transactional(propagation=Propagation.MANDATORY) public void checkLocked(long uid,List<Game> games,List<Long> requested){check(uid,games,requested,true);}
    private QuoteVO calculate(long uid,List<Long> ids,boolean locked){
        if(ids.isEmpty()||ids.size()>50||new HashSet<>(ids).size()!=ids.size())throw error(ErrorCode.INVALID_PARAMETER);
        var sorted=ids.stream().sorted().toList();List<Game> games=new ArrayList<>();
        for(long id:sorted)games.add(locked?prices.lockGameOrNull(id):mapper.selectById(id));
        check(uid,games,sorted,locked);LocalDateTime at=now();
        BigDecimal original=BigDecimal.ZERO,total=BigDecimal.ZERO;List<QuoteItemVO> items=new ArrayList<>();
        for(Game g:games){
            var p=locked?prices.lockPromotions(g.getId()).stream().filter(x->x.getEnabled()==1&&!at.isBefore(x.getStartAt())&&at.isBefore(x.getEndAt())).findFirst().orElse(null):prices.active(g,at);
            BigDecimal current=prices.current(g,p);original=original.add(g.getOriginalPrice());total=total.add(current);
            items.add(new QuoteItemVO(g.getId().toString(),g.getName(),money(g.getOriginalPrice()),money(current)));
        }
        if(total.compareTo(MAX)>0)throw ApiParamSupport.invalidField("gameIds","订单总价超限，请减少购买项");
        return new QuoteVO(items,money(original),money(original.subtract(total)),money(total));
    }
    @Override @Transactional(readOnly=true) public QuoteVO quote(long uid,List<Long> ids){return calculate(uid,ids,false);}
    @Override @Transactional(propagation=Propagation.MANDATORY) public QuoteVO lockedQuote(long uid,List<Long> ids){return calculate(uid,ids,true);}
}
