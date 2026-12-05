package com.arcadia.common.exception;

import org.springframework.http.HttpStatus;

// AI 辅助生成（S3/S4.1）：错误码字典严格遵循 S1.3 第十一章。
public enum ErrorCode {
    INVALID_PARAMETER(HttpStatus.BAD_REQUEST, "请求参数无效"),
    INVALID_IMAGE(HttpStatus.BAD_REQUEST, "图片无法解码或尺寸超限"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "账号或密码不正确"),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "请先登录"),
    TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "登录凭证无效"),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "登录状态已过期，请重新登录"),
    TOKEN_REVOKED(HttpStatus.UNAUTHORIZED, "登录凭证已注销，请重新登录"),
    TOKEN_INVALIDATED(HttpStatus.UNAUTHORIZED, "账户认证状态已变更，请重新登录"),
    ACCOUNT_DISABLED(HttpStatus.UNAUTHORIZED, "账户已被禁用"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "没有访问权限"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "客户不存在"),
    USERNAME_EXISTS(HttpStatus.CONFLICT, "用户名已存在"),
    EMAIL_EXISTS(HttpStatus.CONFLICT, "邮箱已被注册"),
    PASSWORD_MISMATCH(HttpStatus.CONFLICT, "当前密码不正确"),
    FILE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "文件或请求过大"),
    UNSUPPORTED_FILE_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "不支持的图片格式"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "不支持的请求格式"),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁，请稍后再试"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误"),
    AUTH_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "认证服务暂不可用"),
    STORAGE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "文件存储服务暂不可用"),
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
