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
@RestController @RequestMapping("/api/v1/admin/orders") public class AdminOrderController {
    private final OrderQueryService query;public AdminOrderController(OrderQueryService query){this.query=query;}
    @GetMapping public Result<PageResult<AdminOrderSummaryVO>> list(HttpServletRequest r){var q=new QueryParams(r,"userId","status","orderNo","startAt","endAt","page","pageSize","sortBy");var start=q.time("startAt");var end=q.time("endAt");q.range(start,end);return Result.success(query.adminList(new AdminOrderQueryDTO(q.id("userId"),q.enumeration("status",OrderStatus.class),OrderController.no(q.one("orderNo"),true),start,end,q.page(),q.size(),q.sort("CREATED_AT","CREATED_AT","COMPLETED_AT","TOTAL_AMOUNT"))));}
    @GetMapping("/{orderNo}") public Result<AdminOrderDetailVO> detail(@PathVariable String orderNo,HttpServletRequest r){new QueryParams(r);return Result.success(query.adminDetail(OrderController.no(orderNo,false)));}
}
