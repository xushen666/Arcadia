package com.arcadia.trade.vo;
// AI 辅助生成（S4.4）：冻结的交易契约。
import java.time.Instant;
import java.util.List;
import com.arcadia.catalog.vo.RelatedGameVO;
import com.arcadia.trade.enums.*;
import com.arcadia.notification.vo.EmailTaskBriefVO;
public record OrderLineVO(String gameId,String gameName,String originalPrice,String finalPrice,String discountAmount) {}
