package com.arcadia.trade.entity;
// AI 辅助生成（S4.4）：冻结的交易契约。
import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
@TableName("cart_items") public class CartItem {
    @TableId(type=IdType.AUTO) private Long id;
    public Long getId(){return id;}
    public void setId(Long v){this.id=v;}
    private Long userId;
    public Long getUserId(){return userId;}
    public void setUserId(Long v){this.userId=v;}
    private Long gameId;
    public Long getGameId(){return gameId;}
    public void setGameId(Long v){this.gameId=v;}
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt(){return createdAt;}
    public void setCreatedAt(LocalDateTime v){this.createdAt=v;}
}
