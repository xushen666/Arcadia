package com.arcadia.user.dto;

import jakarta.validation.constraints.NotNull;

// AI 辅助生成（S4.1）：玩家注册请求白名单 DTO（S1.3 API-01），禁止包含 role/status/authVersion。
public record RegisterDTO(
    @NotNull(message = "用户名不能为空")
    String username,
    @NotNull(message = "邮箱不能为空")
    String email,
    @NotNull(message = "密码不能为空")
    String password,
    String nickname
) {
}
