package com.arcadia.common.exception;

// AI 辅助生成（S3/S4.1）：业务异常携带统一错误码、可选错误详情及限流重试秒数。
public class BusinessException extends RuntimeException {
    private final ErrorCode errorCode;
    private final Object data;
    private final Long retryAfterSeconds;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.message(), null, null);
    }

    public BusinessException(ErrorCode errorCode, Object data) {
        this(errorCode, errorCode.message(), data, null);
    }

    public BusinessException(ErrorCode errorCode, String message, Object data) {
        this(errorCode, message, data, null);
    }

    public static BusinessException rateLimited(long retryAfterSeconds) {
        return new BusinessException(
            ErrorCode.TOO_MANY_REQUESTS,
            ErrorCode.TOO_MANY_REQUESTS.message(),
            null,
            Math.max(1L, retryAfterSeconds)
        );
    }

    private BusinessException(ErrorCode errorCode, String message, Object data, Long retryAfterSeconds) {
        super(message);
        this.errorCode = errorCode;
        this.data = data;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public ErrorCode errorCode() { return errorCode; }
    public Object data() { return data; }
    public Long retryAfterSeconds() { return retryAfterSeconds; }
}
