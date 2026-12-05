package com.arcadia.trade.entity;
// AI 辅助生成（S4.4）：冻结的交易契约。
import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
@TableName("order_items") public class OrderItem {
    @TableId(type=IdType.AUTO) private Long id;
    public Long getId(){return id;}
    public void setId(Long v){this.id=v;}
    private Long orderId;
    public Long getOrderId(){return orderId;}
    public void setOrderId(Long v){this.orderId=v;}
    private Long gameId;
    public Long getGameId(){return gameId;}
    public void setGameId(Long v){this.gameId=v;}
    private String gameName;
    public String getGameName(){return gameName;}
    public void setGameName(String v){this.gameName=v;}
    private BigDecimal originalPrice;
    public BigDecimal getOriginalPrice(){return originalPrice;}
    public void setOriginalPrice(BigDecimal v){this.originalPrice=v;}
    private BigDecimal finalPrice;
    public BigDecimal getFinalPrice(){return finalPrice;}
    public void setFinalPrice(BigDecimal v){this.finalPrice=v;}
}
