package com.arcadia.common.exception;

import com.arcadia.common.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestValueException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import jakarta.validation.ConstraintViolationException;

// AI 辅助生成（S3）：不把内部异常、SQL 或凭证返回给客户端。
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Object>> business(BusinessException exception) {
        return response(exception.errorCode(), exception.data());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class,
        HttpMessageNotReadableException.class, MissingRequestValueException.class,
        MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Result<Object>> invalid(Exception exception) {
        return response(ErrorCode.INVALID_PARAMETER, null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Object>> tooLarge(MaxUploadSizeExceededException exception) {
        return response(ErrorCode.FILE_TOO_LARGE, null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Result<Object>> unsupported(HttpMediaTypeNotSupportedException exception) {
        return response(ErrorCode.UNSUPPORTED_MEDIA_TYPE, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Object>> unexpected(Exception exception) {
        log.error("Unexpected exception type={}", exception.getClass().getSimpleName());
        return response(ErrorCode.INTERNAL_ERROR, null);
    }

    private ResponseEntity<Result<Object>> response(ErrorCode error, Object data) {
        return ResponseEntity.status(error.status())
            .body(Result.failure(error.name(), error.message(), data));
    }
}
