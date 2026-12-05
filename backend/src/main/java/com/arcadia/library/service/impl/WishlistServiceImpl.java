package com.arcadia.library.service.impl;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import java.time.*;
import java.util.*;
import com.arcadia.common.result.*;
import com.arcadia.catalog.vo.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.library.vo.*;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.ApiParamSupport;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
import com.arcadia.library.dto.WishlistQueryDTO;
import com.arcadia.library.entity.WishlistItem;
import com.arcadia.library.mapper.WishlistItemMapper;
import com.arcadia.library.service.*;
import com.arcadia.catalog.service.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service public class WishlistServiceImpl implements WishlistService {
    private final WishlistItemMapper mapper;private final GamePriceService price;private final GameQueryService games;private final LibraryService library;
    public WishlistServiceImpl(WishlistItemMapper mapper,GamePriceService price,GameQueryService games,LibraryService library){this.mapper=mapper;this.price=price;this.games=games;this.library=library;}
    private WishlistItemVO view(WishlistItem item,boolean owned){RelatedGameVO g=games.related(item.getGameId());String reason=g.status()!=GameStatus.ON_SALE?"GAME_UNAVAILABLE":owned?"GAME_ALREADY_OWNED":null;return new WishlistItemVO(g,ApiParamSupport.toInstant(item.getCreatedAt()),reason==null,reason);}
    @Override @Transactional(readOnly=true) public PageResult<WishlistItemVO> list(long userId,WishlistQueryDTO q){
        var p=mapper.page(new Page<WishlistItem>(q.page(),q.pageSize()),userId,q.sortBy(),now());
        var owned=library.ownedIds(userId,p.getRecords().stream().map(WishlistItem::getGameId).toList());
        return new PageResult<>(p.getRecords().stream().map(i->view(i,owned.contains(i.getGameId()))).toList(),p.getTotal(),q.page(),q.pageSize(),p.getPages());
    }
    @Override @Transactional public WishlistItemVO add(long userId,long gameId){
        var game=price.lockGame(gameId);
        if(game.getStatus()!=GameStatus.ON_SALE.code())throw error(ErrorCode.GAME_UNAVAILABLE);
        if(library.ownedLocked(userId,gameId))throw error(ErrorCode.GAME_ALREADY_OWNED);
        WishlistItem i=mapper.lock(userId,gameId);
        if(i==null){i=new WishlistItem();i.setUserId(userId);i.setGameId(gameId);i.setCreatedAt(now());mapper.insert(i);}
        return view(i,false);
    }
    @Override @Transactional public void remove(long userId,long gameId){mapper.delete(new LambdaQueryWrapper<WishlistItem>().eq(WishlistItem::getUserId,userId).eq(WishlistItem::getGameId,gameId));}
    @Override public Set<Long> wishlistedIds(long userId,List<Long> ids){if(ids.isEmpty())return Set.of();return mapper.selectList(new LambdaQueryWrapper<WishlistItem>().eq(WishlistItem::getUserId,userId).in(WishlistItem::getGameId,ids)).stream().map(WishlistItem::getGameId).collect(Collectors.toSet());}
    @Override @Transactional(propagation=Propagation.MANDATORY) public void removePurchased(long userId,List<Long> ids){if(!ids.isEmpty())mapper.delete(new LambdaQueryWrapper<WishlistItem>().eq(WishlistItem::getUserId,userId).in(WishlistItem::getGameId,ids));}
}
