package com.arcadia.notification.vo;
// AI 辅助生成（S4.4）：冻结的交易契约。
import java.util.List;import java.time.Instant;
public record EmailContentVO(String orderNo,List<String> gameNames,String totalAmount,Instant purchasedAt){}
