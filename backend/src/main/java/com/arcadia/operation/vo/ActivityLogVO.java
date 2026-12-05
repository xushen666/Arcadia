package com.arcadia.operation.vo;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
import java.time.*;import java.util.List;import com.arcadia.operation.enums.ActivityType;
public record ActivityLogVO(String id,String userId,String username,String gameId,String gameName,ActivityType actionType,String orderNo,Instant createdAt){}
