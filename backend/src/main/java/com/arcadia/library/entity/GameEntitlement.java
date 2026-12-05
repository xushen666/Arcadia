package com.arcadia.library.entity;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;
@TableName("game_entitlements") public class GameEntitlement {
    @TableId(type=IdType.AUTO) private Long id;
    public Long getId(){return id;}
    public void setId(Long value){this.id=value;}
    private Long userId;
    public Long getUserId(){return userId;}
    public void setUserId(Long value){this.userId=value;}
    private Long gameId;
    public Long getGameId(){return gameId;}
    public void setGameId(Long value){this.gameId=value;}
    private Long orderItemId;
    public Long getOrderItemId(){return orderItemId;}
    public void setOrderItemId(Long value){this.orderItemId=value;}
    private LocalDateTime acquiredAt;
    public LocalDateTime getAcquiredAt(){return acquiredAt;}
    public void setAcquiredAt(LocalDateTime value){this.acquiredAt=value;}
}
