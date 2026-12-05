package com.arcadia.trade.dto;
// AI 辅助生成（S4.4）：冻结的交易契约。
import java.util.List;import java.time.LocalDateTime;import com.arcadia.trade.enums.OrderStatus;
public record AdminOrderQueryDTO(Long userId,OrderStatus status,String orderNo,LocalDateTime startAt,LocalDateTime endAt,int page,int pageSize,String sortBy) {}
