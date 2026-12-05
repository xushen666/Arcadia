package com.arcadia.user.dto;

import com.arcadia.user.enums.IdentifierType;
import jakarta.validation.constraints.NotNull;

// AI 辅助生成（S4.1）：登录请求 DTO（S1.3 API-02）。
public record LoginDTO(
    @NotNull(message = "登录标识不能为空")
    String identifier,
    @NotNull(message = "登录方式不能为空")
    IdentifierType identifierType,
    @NotNull(message = "密码不能为空")
    String password
) {
}
