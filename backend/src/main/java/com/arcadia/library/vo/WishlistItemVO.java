package com.arcadia.library.vo;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import com.arcadia.catalog.vo.RelatedGameVO;
import java.time.Instant;
public record WishlistItemVO(RelatedGameVO game,Instant createdAt,boolean purchasable,String unavailableReason) {}
