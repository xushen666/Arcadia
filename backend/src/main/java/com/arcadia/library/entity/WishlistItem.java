package com.arcadia.library.entity;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;
@TableName("wishlist_items") public class WishlistItem {
    @TableId(type=IdType.AUTO) private Long id;
    public Long getId(){return id;}
    public void setId(Long value){this.id=value;}
    private Long userId;
    public Long getUserId(){return userId;}
    public void setUserId(Long value){this.userId=value;}
    private Long gameId;
    public Long getGameId(){return gameId;}
    public void setGameId(Long value){this.gameId=value;}
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt(){return createdAt;}
    public void setCreatedAt(LocalDateTime value){this.createdAt=value;}
}
