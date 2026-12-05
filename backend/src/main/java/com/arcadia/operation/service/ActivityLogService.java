package com.arcadia.operation.service;
// AI 辅助生成（S4.2）。
public interface ActivityLogService {
    void recordView(Long userId,long gameId);
    void recordPurchase(long userId,long gameId,long orderItemId,java.time.LocalDateTime at);
    com.arcadia.common.result.PageResult<com.arcadia.operation.vo.ActivityLogVO> list(com.arcadia.operation.dto.ActivityLogQueryDTO q);
}
