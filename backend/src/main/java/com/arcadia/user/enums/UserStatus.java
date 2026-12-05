package com.arcadia.user.enums;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;

// AI 辅助生成（S4.1）：遵循 S1.2 §5.1 固定账户状态数值映射（0=DISABLED, 1=ACTIVE）。
public enum UserStatus {
    DISABLED(0),
    ACTIVE(1);

    private final int code;

    UserStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static UserStatus fromCode(Integer code) {
        if (code == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
        return switch (code) {
            case 0 -> DISABLED;
            case 1 -> ACTIVE;
            default -> throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        };
    }
}
