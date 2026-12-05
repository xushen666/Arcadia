package com.arcadia.catalog.service.impl;
import com.arcadia.catalog.cache.CatalogCache;
import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.entity.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.catalog.mapper.*;
import com.arcadia.catalog.service.*;
import com.arcadia.catalog.vo.AdminPromotionVO;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.result.PageResult;
import com.arcadia.common.web.ApiParamSupport;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
// AI 辅助生成（S4.2）：同一商品锁串行化改价、启停和时间段校验。
@Service
public class PromotionServiceImpl implements PromotionService {
    private final PromotionMapper promotions;private final GameMapper games;
    private final GamePriceService price;private final CatalogCache cache;
    public PromotionServiceImpl(PromotionMapper promotions,GameMapper games,GamePriceService price,CatalogCache cache){
        this.promotions=promotions;this.games=games;this.price=price;this.cache=cache;
    }
    private boolean enabled(Boolean value){if(value==null)throw ApiParamSupport.invalidField("enabled","不能为空");return value;}
    private PromotionPhase phase(Promotion p,LocalDateTime n){
        if(p.getEnabled()==0)return PromotionPhase.DISABLED;
        if(n.isBefore(p.getStartAt()))return PromotionPhase.UPCOMING;
        if(!n.isBefore(p.getEndAt()))return PromotionPhase.ENDED;
        return PromotionPhase.ACTIVE;
    }
    private AdminPromotionVO view(Promotion p,Game g,LocalDateTime n){
        return new AdminPromotionVO(p.getId().toString(),p.getName(),money(p.getSalePrice()),ApiParamSupport.toInstant(p.getStartAt()),ApiParamSupport.toInstant(p.getEndAt()),
            g.getId().toString(),g.getName(),GameStatus.fromCode(g.getStatus()),p.getEnabled()==1,phase(p,n),ApiParamSupport.toInstant(p.getCreatedAt()),ApiParamSupport.toInstant(p.getUpdatedAt()));
    }
    private void validate(Promotion p,Game g,List<Promotion> existing,LocalDateTime n,boolean ended){
        if(!p.getStartAt().isBefore(p.getEndAt()))throw ApiParamSupport.invalidField("endAt","结束必须晚于开始");
        if(!ended&&!p.getEndAt().isAfter(n))throw ApiParamSupport.invalidField("endAt","结束时间必须晚于当前时间");
        if(p.getEnabled()==0)return;
        if(p.getEndAt().isAfter(n)&&p.getSalePrice().compareTo(g.getOriginalPrice())>0)throw error(ErrorCode.PROMOTION_PRICE_INVALID);
        for(Promotion other:existing){
            if(other.getId().equals(p.getId())||other.getEnabled()==0)continue;
            if(p.getStartAt().isBefore(other.getEndAt())&&other.getStartAt().isBefore(p.getEndAt()))throw error(ErrorCode.PROMOTION_OVERLAP);
        }
    }
    @Override @Transactional(readOnly=true) public PageResult<AdminPromotionVO> list(PromotionQueryDTO q){
        LocalDateTime n=now();var w=new LambdaQueryWrapper<Promotion>();
        if(q.gameId()!=null)w.eq(Promotion::getGameId,q.gameId());
        if(q.keyword()!=null)w.like(Promotion::getName,ApiParamSupport.escapeLike(q.keyword()));
        if(q.enabled()!=null)w.eq(Promotion::getEnabled,q.enabled()?1:0);
        if(q.phase()!=null)switch(q.phase()){
            case DISABLED->w.eq(Promotion::getEnabled,0);
            case UPCOMING->w.eq(Promotion::getEnabled,1).gt(Promotion::getStartAt,n);
            case ACTIVE->w.eq(Promotion::getEnabled,1).le(Promotion::getStartAt,n).gt(Promotion::getEndAt,n);
            case ENDED->w.eq(Promotion::getEnabled,1).le(Promotion::getEndAt,n);
        }
        switch(q.sortBy()){
            case "END_AT"->w.orderByDesc(Promotion::getEndAt,Promotion::getId);
            case "CREATED_AT"->w.orderByDesc(Promotion::getCreatedAt,Promotion::getId);
            default->w.orderByDesc(Promotion::getStartAt,Promotion::getId);
        }
        var page=promotions.selectPage(new Page<>(q.page(),q.pageSize()),w);
        return new PageResult<>(page.getRecords().stream().map(p->view(p,games.selectById(p.getGameId()),n)).toList(),page.getTotal(),q.page(),q.pageSize(),page.getPages());
    }
    @Override @Transactional public AdminPromotionVO create(CreatePromotionDTO dto){
        long gameId=ApiParamSupport.parseId(dto.getGameId(),"gameId");Game game=price.lockGame(gameId);
        if(game.getStatus()==GameStatus.ARCHIVED.code())throw error(ErrorCode.GAME_STATE_CONFLICT);
        LocalDateTime n=now();Promotion p=new Promotion();p.setGameId(gameId);p.setName(text(dto.getName(),"name",100,400,true));
        p.setSalePrice(money(dto.getSalePrice(),"salePrice"));p.setStartAt(time(dto.getStartAt(),"startAt"));p.setEndAt(time(dto.getEndAt(),"endAt"));
        p.setEnabled(!dto.has("enabled")||enabled(dto.getEnabled())?1:0);p.setCreatedAt(n);p.setUpdatedAt(n);
        validate(p,game,price.lockPromotions(gameId),n,false);promotions.insert(p);cache.invalidateAfterCommit(gameId);return view(p,game,n);
    }
    @Override @Transactional public AdminPromotionVO update(long id,UpdatePromotionDTO dto){
        if(dto.empty())throw error(ErrorCode.INVALID_PARAMETER);
        Promotion observed=promotions.selectById(id);if(observed==null)throw error(ErrorCode.PROMOTION_NOT_FOUND);
        Game game=price.lockGame(observed.getGameId());List<Promotion> locked=price.lockPromotions(game.getId());
        Promotion p=locked.stream().filter(x->x.getId()==id).findFirst().orElseThrow(()->error(ErrorCode.PROMOTION_NOT_FOUND));
        LocalDateTime n=now();boolean ended=!p.getEndAt().isAfter(n);
        if(game.getStatus()==GameStatus.ARCHIVED.code()&&(!dto.has("enabled")||!Boolean.FALSE.equals(dto.getEnabled())||dto.has("name")||dto.has("salePrice")||dto.has("startAt")||dto.has("endAt")))
            throw error(ErrorCode.GAME_STATE_CONFLICT);
        if(ended&&(dto.has("salePrice")||dto.has("startAt")||dto.has("endAt")||(dto.has("enabled")&&Boolean.TRUE.equals(dto.getEnabled())&&p.getEnabled()==0)))
            throw error(ErrorCode.PROMOTION_STATE_CONFLICT);
        if(dto.has("name"))p.setName(text(dto.getName(),"name",100,400,true));
        if(dto.has("salePrice"))p.setSalePrice(money(dto.getSalePrice(),"salePrice"));
        if(dto.has("startAt"))p.setStartAt(time(dto.getStartAt(),"startAt"));
        if(dto.has("endAt"))p.setEndAt(time(dto.getEndAt(),"endAt"));
        if(dto.has("enabled"))p.setEnabled(enabled(dto.getEnabled())?1:0);
        validate(p,game,locked,n,ended);p.setUpdatedAt(n);promotions.updateById(p);cache.invalidateAfterCommit(game.getId());return view(p,game,n);
    }
}
