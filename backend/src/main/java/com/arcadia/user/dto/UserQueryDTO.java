package com.arcadia.user.dto;

import com.arcadia.user.enums.UserStatus;

// AI 辅助生成（S4.1）：后台客户列表查询参数 DTO（S1.3 API-09）。
public record UserQueryDTO(
    String keyword,
    UserStatus status,
    String startAt,
    String endAt,
    Integer page,
    Integer pageSize,
    String sortBy
) {
}
