package com.arcadia.trade.service;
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
public interface OrderQueryService {
 OrderDetailVO detail(long uid,String no);OrderDetailVO view(Order order);
 PageResult<OrderSummaryVO> list(long uid,OrderQueryDTO q);
 PageResult<AdminOrderSummaryVO> adminList(AdminOrderQueryDTO q);AdminOrderDetailVO adminDetail(String no);
 PaymentResultVO paymentResult(Order order);
}
