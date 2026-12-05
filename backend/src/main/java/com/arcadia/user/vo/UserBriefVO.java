package com.arcadia.user.vo;

import com.arcadia.common.json.IdStringSerializer;
import com.arcadia.user.enums.UserRole;
import tools.jackson.databind.annotation.JsonSerialize;

// AI 辅助生成（S4.1）：对应 S1.3 §4.4 UserBrief。
public record UserBriefVO(
    @JsonSerialize(using = IdStringSerializer.class)
    Long id,
    String username,
    String nickname,
    UserRole role,
    String avatarUrl
) {
}
