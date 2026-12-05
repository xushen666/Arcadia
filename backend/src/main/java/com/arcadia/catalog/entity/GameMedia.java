package com.arcadia.catalog.entity;
import com.baomidou.mybatisplus.annotation.*;
import java.time.*;
import java.math.BigDecimal;
// AI 辅助生成（S4.2）：对应冻结数据字典；不直接作为 HTTP 响应。
@TableName("game_media")
public class GameMedia {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long gameId;
    private Integer mediaType;
    private String objectKey;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getGameId() { return gameId; }
    public void setGameId(Long gameId) { this.gameId = gameId; }
    public Integer getMediaType() { return mediaType; }
    public void setMediaType(Integer mediaType) { this.mediaType = mediaType; }
    public String getObjectKey() { return objectKey; }
    public void setObjectKey(String objectKey) { this.objectKey = objectKey; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
