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
import java.util.stream.Collectors;
@Service public class CartServiceImpl implements CartService{
    private final CartItemMapper mapper;private final GamePriceService price;private final GameQueryService games;private final LibraryService library;
    public CartServiceImpl(CartItemMapper mapper,GamePriceService price,GameQueryService games,LibraryService library){this.mapper=mapper;this.price=price;this.games=games;this.library=library;}
    private LambdaQueryWrapper<CartItem> user(long uid){return new LambdaQueryWrapper<CartItem>().eq(CartItem::getUserId,uid);}
    private CartItemVO view(CartItem row,boolean owned){var g=games.related(row.getGameId());String reason=g.status()!=GameStatus.ON_SALE?"GAME_UNAVAILABLE":owned?"GAME_ALREADY_OWNED":null;return new CartItemVO(g,toInstant(row.getCreatedAt()),reason==null,reason);}
    @Override @Transactional(readOnly=true) public CartResultVO list(long uid){
        var rows=mapper.selectList(user(uid).orderByDesc(CartItem::getCreatedAt,CartItem::getId));
        var owned=library.ownedIds(uid,rows.stream().map(CartItem::getGameId).toList());
        var items=rows.stream().map(r->view(r,owned.contains(r.getGameId()))).toList();
        var eligible=items.stream().filter(CartItemVO::purchasable).toList();
        BigDecimal total=eligible.stream().map(i->new BigDecimal(i.game().currentPrice())).reduce(BigDecimal.ZERO,BigDecimal::add);
        return new CartResultVO(items,eligible.size(),money(total));
    }
    @Override @Transactional public CartItemVO add(long uid,long gid){
        Game game=price.lockGame(gid);if(game.getStatus()!=GameStatus.ON_SALE.code())throw error(ErrorCode.GAME_UNAVAILABLE);
        if(library.ownedLocked(uid,gid))throw error(ErrorCode.GAME_ALREADY_OWNED);
        CartItem row=mapper.lock(uid,gid);
        if(row==null){row=new CartItem();row.setUserId(uid);row.setGameId(gid);row.setCreatedAt(now());mapper.insert(row);}return view(row,false);
    }
    @Override @Transactional public void remove(long uid,long gid){mapper.delete(user(uid).eq(CartItem::getGameId,gid));}
    @Override @Transactional public void clear(long uid){mapper.delete(user(uid));}
    @Override public Set<Long> cartIds(long uid,List<Long> ids){if(ids.isEmpty())return Set.of();return mapper.selectList(user(uid).in(CartItem::getGameId,ids)).stream().map(CartItem::getGameId).collect(Collectors.toSet());}
    @Override @Transactional(propagation=Propagation.MANDATORY) public void removePurchased(long uid,List<Long> ids){if(!ids.isEmpty())mapper.delete(user(uid).in(CartItem::getGameId,ids));}
}
