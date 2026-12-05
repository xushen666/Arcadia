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
@RestController @RequestMapping("/api/v1/me/orders") public class OrderController {
    private final OrderService orders;private final OrderQueryService query;private final PaymentService payments;
    public OrderController(OrderService orders,OrderQueryService query,PaymentService payments){this.orders=orders;this.query=query;this.payments=payments;}
    private long uid(){return AuthenticatedUser.requireCurrent().id();}
    static String no(String v,boolean optional){if(v==null&&optional)return null;if(v==null||v.isBlank()||v.length()>40)throw invalidField("orderNo","订单号长度须为 1～40");return v;}
    @PostMapping public ResponseEntity<Result<OrderDetailVO>> create(@RequestHeader("Idempotency-Key") String key,@RequestBody CreateOrderDTO dto){var created=orders.create(uid(),key,dto);return ResponseEntity.status(created.replay()?200:201).body(Result.success(created.order()));}
    @GetMapping public Result<PageResult<OrderSummaryVO>> list(HttpServletRequest r){var q=new QueryParams(r,"status","orderNo","startAt","endAt","page","pageSize","sortBy");var start=q.time("startAt");var end=q.time("endAt");q.range(start,end);return Result.success(query.list(uid(),new OrderQueryDTO(q.enumeration("status",OrderStatus.class),no(q.one("orderNo"),true),start,end,q.page(),q.size(),q.sort("CREATED_AT","CREATED_AT"))));}
    @GetMapping("/{orderNo}") public Result<OrderDetailVO> detail(@PathVariable String orderNo,HttpServletRequest r){new QueryParams(r);return Result.success(query.detail(uid(),no(orderNo,false)));}
    @PostMapping("/{orderNo}/pay") public Result<PaymentResultVO> pay(@PathVariable String orderNo,HttpServletRequest r){new QueryParams(r);return Result.success(payments.pay(uid(),no(orderNo,false)));}
    @PostMapping("/{orderNo}/cancel") public Result<OrderDetailVO> cancel(@PathVariable String orderNo,HttpServletRequest r){new QueryParams(r);return Result.success(orders.cancel(uid(),no(orderNo,false)));}
}
