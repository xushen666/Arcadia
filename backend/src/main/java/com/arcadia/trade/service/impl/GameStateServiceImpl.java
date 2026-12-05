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
@Service public class GameStateServiceImpl implements GameStateService{
    private final LibraryService library;private final WishlistService wishlist;private final CartService cart;
    public GameStateServiceImpl(LibraryService library,WishlistService wishlist,CartService cart){this.library=library;this.wishlist=wishlist;this.cart=cart;}
    @Override @Transactional(readOnly=true) public List<GameStateVO> states(long uid,List<Long> ids){var owned=library.ownedIds(uid,ids);var wished=wishlist.wishlistedIds(uid,ids);var inCart=cart.cartIds(uid,ids);return ids.stream().map(id->new GameStateVO(id.toString(),owned.contains(id),inCart.contains(id),wished.contains(id))).toList();}
}
