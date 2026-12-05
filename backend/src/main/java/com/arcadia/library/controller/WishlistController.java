package com.arcadia.library.controller;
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
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import com.arcadia.user.security.AuthenticatedUser;
import com.arcadia.common.web.QueryParams;
import com.arcadia.library.service.*;
import com.arcadia.library.dto.*;
@RestController @RequestMapping("/api/v1/me/wishlist")
public class WishlistController {
    private final WishlistService wishlist;public WishlistController(WishlistService wishlist){this.wishlist=wishlist;}
    @GetMapping public Result<PageResult<WishlistItemVO>> list(HttpServletRequest request){var q=new QueryParams(request,"page","pageSize","sortBy");return Result.success(wishlist.list(AuthenticatedUser.requireCurrent().id(),new WishlistQueryDTO(q.page(),q.size(),q.sort("CREATED_AT","CREATED_AT","PRICE"))));}
    @PutMapping("/items/{gameId}") public Result<WishlistItemVO> add(@PathVariable String gameId,HttpServletRequest request){new QueryParams(request);return Result.success(wishlist.add(AuthenticatedUser.requireCurrent().id(),ApiParamSupport.parseId(gameId,"gameId")));}
    @DeleteMapping("/items/{gameId}") public Result<Void> remove(@PathVariable String gameId,HttpServletRequest request){new QueryParams(request);wishlist.remove(AuthenticatedUser.requireCurrent().id(),ApiParamSupport.parseId(gameId,"gameId"));return Result.success(null);}
}
