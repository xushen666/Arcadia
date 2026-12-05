package com.arcadia.common.result;

import org.slf4j.MDC;

// AI 辅助生成（S3）：统一响应字段沿用 S1.3。
public record Result<T>(String code, String message, T data, String requestId) {
    public static <T> Result<T> success(T data) {
        return new Result<>("SUCCESS", "操作成功", data, MDC.get("requestId"));
    }

    public static Result<Object> failure(String code, String message, Object data) {
        return new Result<>(code, message, data, MDC.get("requestId"));
    }
}
