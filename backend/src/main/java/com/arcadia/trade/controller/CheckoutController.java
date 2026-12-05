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
@RestController @RequestMapping("/api/v1/me/checkout") public class CheckoutController {
    private final CheckoutService checkout;public CheckoutController(CheckoutService checkout){this.checkout=checkout;}
    @PostMapping("/quote") public Result<QuoteVO> quote(@RequestBody CheckoutQuoteDTO dto){return Result.success(checkout.quote(AuthenticatedUser.requireCurrent().id(),QueryParams.ids(dto.gameIds(),"gameIds",50,true)));}
}
