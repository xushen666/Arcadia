package com.arcadia.trade.controller;
import com.arcadia.trade.service.*;
import com.arcadia.trade.dto.*;
import com.arcadia.trade.vo.*;
import com.arcadia.trade.enums.*;
import com.arcadia.common.result.*;
import com.arcadia.common.web.*;
import com.arcadia.user.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import java.util.*;
import static com.arcadia.common.web.ApiParamSupport.*;
// AI 辅助生成（S4.4）。
@RestController @RequestMapping("/api/v1/me/cart") public class CartController {
    private final CartService cart; public CartController(CartService cart){this.cart=cart;}
    private long uid(){return AuthenticatedUser.requireCurrent().id();}
    @GetMapping public Result<CartResultVO> list(HttpServletRequest r){new QueryParams(r);return Result.success(cart.list(uid()));}
    @PutMapping("/items/{gameId}") public Result<CartItemVO> add(@PathVariable String gameId,HttpServletRequest r){new QueryParams(r);return Result.success(cart.add(uid(),parseId(gameId,"gameId")));}
    @DeleteMapping("/items/{gameId}") public Result<Void> remove(@PathVariable String gameId,HttpServletRequest r){new QueryParams(r);cart.remove(uid(),parseId(gameId,"gameId"));return Result.success(null);}
    @DeleteMapping("/items") public Result<Void> clear(HttpServletRequest r){new QueryParams(r);cart.clear(uid());return Result.success(null);}
}
