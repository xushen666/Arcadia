package com.arcadia.common.exception;

import org.springframework.http.HttpStatus;

// AI 辅助生成（S3/S4.1）：错误码字典严格遵循 S1.3 第十一章。
public enum ErrorCode {
    GAME_UNAVAILABLE(HttpStatus.CONFLICT,"游戏不可购买"),
    GAME_ALREADY_OWNED(HttpStatus.CONFLICT,"已拥有该游戏"),
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND,"订单不存在"),
    ORDER_EXPIRED(HttpStatus.CONFLICT,"订单已超时"),
    ORDER_STATE_CONFLICT(HttpStatus.CONFLICT,"订单状态冲突"),
    IDEMPOTENCY_CONFLICT(HttpStatus.CONFLICT,"同一幂等键的内容不同"),
    PRICE_CHANGED(HttpStatus.CONFLICT,"商品价格已变化，请重新确认"),
    PAYMENT_FAILED(HttpStatus.UNPROCESSABLE_ENTITY,"模拟支付失败"),
    EMAIL_TASK_NOT_FOUND(HttpStatus.NOT_FOUND,"邮件任务不存在"),
    EMAIL_TASK_STATE_CONFLICT(HttpStatus.CONFLICT,"邮件任务不是失败状态"),
    INVALID_TERM(HttpStatus.BAD_REQUEST, "分类项无效"),
    GAME_NOT_FOUND(HttpStatus.NOT_FOUND, "游戏不存在"),
    TERM_NOT_FOUND(HttpStatus.NOT_FOUND, "分类项不存在"),
    PROMOTION_NOT_FOUND(HttpStatus.NOT_FOUND, "促销不存在"),
    MEDIA_NOT_FOUND(HttpStatus.NOT_FOUND, "媒体不存在"),
    GAME_STATE_CONFLICT(HttpStatus.CONFLICT, "商品状态禁止操作"),
    GAME_INFORMATION_INCOMPLETE(HttpStatus.CONFLICT, "商品信息不完整"),
    REQUIRED_MEDIA_MISSING(HttpStatus.CONFLICT, "缺少必要封面"),
    TERM_IN_USE(HttpStatus.CONFLICT, "分类项仍被引用"),
    TERM_NAME_EXISTS(HttpStatus.CONFLICT, "同类型分类项名称已存在"),
    PROMOTION_PRICE_INVALID(HttpStatus.CONFLICT, "促销价格不合法"),
    PROMOTION_OVERLAP(HttpStatus.CONFLICT, "启用促销时间重叠"),
    PROMOTION_STATE_CONFLICT(HttpStatus.CONFLICT, "促销状态禁止操作"),
    MEDIA_POSITION_CONFLICT(HttpStatus.CONFLICT, "媒体位置冲突"),
    MEDIA_SET_CHANGED(HttpStatus.CONFLICT, "截图集合已变化"),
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
