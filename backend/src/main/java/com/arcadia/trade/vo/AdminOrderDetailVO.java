package com.arcadia.trade.vo;
// AI 辅助生成（S4.4）：冻结的交易契约。
import java.time.Instant;
import java.util.List;
import com.arcadia.catalog.vo.RelatedGameVO;
import com.arcadia.trade.enums.*;
import com.arcadia.notification.vo.EmailTaskBriefVO;
public record AdminOrderDetailVO(String orderNo,OrderStatus status,String totalAmount,long itemCount,Instant createdAt,Instant expiresAt,Instant completedAt,Instant cancelledAt,boolean payable,List<OrderLineVO> items,String originalAmount,String discountAmount,PaymentViewVO payment,CustomerBriefVO customer,EmailTaskBriefVO emailTask) {}
