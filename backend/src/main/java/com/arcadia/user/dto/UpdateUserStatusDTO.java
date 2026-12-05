package com.arcadia.user.dto;

import com.arcadia.user.enums.UserStatus;
import jakarta.validation.constraints.NotNull;

// AI 辅助生成（S4.1）：后台启用/禁用玩家请求 DTO（S1.3 API-11），禁止公开角色变更字段。
public record UpdateUserStatusDTO(
    @NotNull(message = "账户状态不能为空")
    UserStatus status
) {
}
