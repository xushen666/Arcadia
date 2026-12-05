package com.arcadia.catalog.service.impl;
import com.arcadia.catalog.entity.*;
import com.arcadia.catalog.enums.GameStatus;
import com.arcadia.catalog.mapper.*;
import com.arcadia.catalog.service.GamePriceService;
import com.arcadia.common.exception.ErrorCode;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.math.*;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import static com.arcadia.catalog.service.impl.CatalogRules.error;
// AI 辅助生成（S4.2）：统一半开区间、原价和折扣计算；事务内锁保持到调用方提交。
@Service
public class GamePriceServiceImpl implements GamePriceService {
    private final GameMapper games;
    private final PromotionMapper promotions;
    public GamePriceServiceImpl(GameMapper games,PromotionMapper promotions){this.games=games;this.promotions=promotions;}
    @Override
    public SaleQuote quoteForOnSale(long gameId, LocalDateTime at) {
        Game game = games.selectOne(new LambdaQueryWrapper<Game>()
            .select(Game::getId, Game::getName, Game::getStatus, Game::getOriginalPrice)
            .eq(Game::getId, gameId).eq(Game::getStatus, GameStatus.ON_SALE.code()));
        return game == null ? null : new SaleQuote(
            game.getName(), game.getOriginalPrice(), current(game, active(game, at)));
    }
    @Override
    public boolean isOnSale(long gameId) {
        return games.selectCount(new LambdaQueryWrapper<Game>()
            .eq(Game::getId, gameId).eq(Game::getStatus, GameStatus.ON_SALE.code())) > 0;
    }
    @Override @Transactional(propagation=Propagation.MANDATORY)
    public Game lockGame(long gameId){
        Game game=games.lock(gameId);
        if(game==null)throw error(ErrorCode.GAME_NOT_FOUND);
        return game;
    }
    @Override @Transactional(propagation=Propagation.MANDATORY) public Game lockGameOrNull(long gameId){return games.lock(gameId);}
    @Override public Promotion active(Game game,LocalDateTime now){
        if(game.getStatus()!=GameStatus.ON_SALE.code())return null;
        return promotions.selectOne(new LambdaQueryWrapper<Promotion>()
            .eq(Promotion::getGameId,game.getId()).eq(Promotion::getEnabled,1)
            .le(Promotion::getStartAt,now).gt(Promotion::getEndAt,now).orderByAsc(Promotion::getId).last("LIMIT 1"));
    }
    @Override public BigDecimal current(Game game,Promotion promotion){
        if(game.getStatus()!=GameStatus.ON_SALE.code())return null;
        return promotion==null?game.getOriginalPrice():promotion.getSalePrice();
    }
    @Override public int discount(BigDecimal original,BigDecimal current){
        if(current==null || original.signum()==0)return 0;
        return original.subtract(current).multiply(BigDecimal.valueOf(100)).divide(original,0,RoundingMode.DOWN).intValueExact();
    }
    @Override @Transactional(propagation=Propagation.MANDATORY)
    public List<Promotion> lockPromotions(long gameId){
        return promotions.selectList(new LambdaQueryWrapper<Promotion>().eq(Promotion::getGameId,gameId)
            .orderByAsc(Promotion::getId).last("FOR UPDATE"));
    }
    @Override @Transactional(propagation=Propagation.MANDATORY)
    public void validateOriginalPrice(long gameId,BigDecimal proposed,LocalDateTime now){
        for(Promotion p:lockPromotions(gameId))
            if(p.getEnabled()==1 && p.getEndAt().isAfter(now) && p.getSalePrice().compareTo(proposed)>0)
                throw error(ErrorCode.PROMOTION_PRICE_INVALID);
    }
    @Override public LocalDateTime nextBoundary(Long gameId,LocalDateTime now){
        return promotions.nextBoundary(gameId,now);
    }
}
