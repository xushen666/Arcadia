package com.arcadia.user.security;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.user.enums.UserRole;
import java.time.Instant;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

// AI 辅助生成（S4.1）：安全上下文中已通过签名、撤销与当前数据库状态校验的用户主体（S1.4 §3.2.1）。
public record AuthenticatedUser(
    Long id,
    String username,
    String nickname,
    UserRole role,
    int authVersion,
    String jti,
    Instant expiresAt
) {
    public static AuthenticatedUser requireCurrent() {
        AuthenticatedUser current = currentOrNull();
        if (current == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED);
        }
        return current;
    }

    public static AuthenticatedUser currentOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        return null;
    }
}
