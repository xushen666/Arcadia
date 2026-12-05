package com.arcadia.user.dto;

import jakarta.validation.constraints.NotNull;

// AI 辅助生成（S4.1）：密码修改请求 DTO（S1.3 API-06）。
public record ChangePasswordDTO(
    @NotNull(message = "当前密码不能为空")
    String oldPassword,
    @NotNull(message = "新密码不能为空")
    String newPassword
) {
}
