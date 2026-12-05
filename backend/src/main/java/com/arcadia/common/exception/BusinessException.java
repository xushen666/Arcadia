package com.arcadia.common.exception;

// AI 辅助生成（S3）。
public class BusinessException extends RuntimeException {
    private final ErrorCode errorCode;
    private final Object data;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public BusinessException(ErrorCode errorCode, Object data) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.data = data;
    }

    public ErrorCode errorCode() { return errorCode; }
    public Object data() { return data; }
}
