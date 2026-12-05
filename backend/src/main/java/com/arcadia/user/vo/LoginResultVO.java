package com.arcadia.user.vo;

// AI 辅助生成（S4.1）：对应 S1.3 §4.6 LoginResult。
public record LoginResultVO(
    String accessToken,
    String tokenType,
    int expiresIn,
    UserBriefVO user
) {
}
