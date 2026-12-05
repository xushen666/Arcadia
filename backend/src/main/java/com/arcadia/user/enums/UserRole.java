package com.arcadia.user.enums;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;

// AI 辅助生成（S4.1）：遵循 S1.2 §5.1 固定角色数值映射，不使用枚举自然顺序。
public enum UserRole {
    PLAYER(0),
    ADMIN(1);

    private final int code;

    UserRole(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static UserRole fromCode(Integer code) {
        if (code == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
        return switch (code) {
            case 0 -> PLAYER;
            case 1 -> ADMIN;
            default -> throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        };
    }
}
