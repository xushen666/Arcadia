package com.arcadia.operation.dto;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
import java.time.LocalDateTime;import com.arcadia.operation.enums.ActivityType;
public record ActivityLogQueryDTO(Long userId,Long gameId,ActivityType actionType,LocalDateTime startAt,LocalDateTime endAt,int page,int pageSize){}
