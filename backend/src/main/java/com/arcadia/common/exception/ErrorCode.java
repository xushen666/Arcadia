package com.arcadia.common.exception;

import org.springframework.http.HttpStatus;

// AI 辅助生成（S3）：仅加入初始化实际使用的既有错误码。
public enum ErrorCode {
    INVALID_PARAMETER(HttpStatus.BAD_REQUEST, "请求参数无效"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "请先登录"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "没有访问权限"),
    FILE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "文件或请求过大"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "不支持的请求格式"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误"),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "必要服务暂不可用");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() { return status; }
    public String message() { return message; }
}
