package com.arcadia.user.vo;

import com.arcadia.common.json.IdStringSerializer;
import com.arcadia.user.enums.UserRole;
import com.arcadia.user.enums.UserStatus;
import java.time.Instant;
import tools.jackson.databind.annotation.JsonSerialize;

// AI 辅助生成（S4.1）：对应 S1.3 §4.8 AdminUser。
public record AdminUserVO(
    @JsonSerialize(using = IdStringSerializer.class)
    Long id,
    String username,
    String nickname,
    UserRole role,
    String avatarUrl,
    String email,
    Instant createdAt,
    Instant lastLoginAt,
    UserStatus status,
    Instant updatedAt
) {
}
