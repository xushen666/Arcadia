package com.arcadia.common.exception;

import com.arcadia.common.result.Result;
import com.arcadia.common.validation.FieldError;
import com.arcadia.common.validation.ValidationErrors;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestValueException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

// AI 辅助生成（S3/S4.1）：统一转换异常响应，不回显密码/令牌，不把内部异常、SQL 或凭证返回给客户端。
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Object>> business(BusinessException exception) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(exception.errorCode().status());
        if (exception.retryAfterSeconds() != null) {
            builder.header(HttpHeaders.RETRY_AFTER, String.valueOf(exception.retryAfterSeconds()));
        }
        return builder.body(Result.failure(
            exception.errorCode().name(),
            exception.getMessage(),
            exception.data()
        ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Object>> validation(MethodArgumentNotValidException exception) {
        List<FieldError> fields = exception.getBindingResult().getFieldErrors().stream()
            .map(err -> new FieldError(err.getField(), sanitizeReason(err.getDefaultMessage())))
            .toList();
        return response(ErrorCode.INVALID_PARAMETER, fields.isEmpty() ? null : new ValidationErrors(fields));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Object>> constraint(ConstraintViolationException exception) {
        List<FieldError> fields = exception.getConstraintViolations().stream()
            .map(v -> {
                String path = v.getPropertyPath() == null ? "" : v.getPropertyPath().toString();
                int dot = path.lastIndexOf('.');
                String field = dot >= 0 ? path.substring(dot + 1) : path;
                return new FieldError(field, sanitizeReason(v.getMessage()));
            })
            .toList();
        return response(ErrorCode.INVALID_PARAMETER, fields.isEmpty() ? null : new ValidationErrors(fields));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingRequestValueException.class,
        MethodArgumentTypeMismatchException.class, MissingServletRequestPartException.class,
        HttpRequestMethodNotSupportedException.class})
    public ResponseEntity<Result<Object>> invalid(Exception exception) {
        return response(ErrorCode.INVALID_PARAMETER, null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Object>> tooLarge(MaxUploadSizeExceededException exception) {
        return response(ErrorCode.FILE_TOO_LARGE, null);
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Result<Object>> multipart(MultipartException exception) {
        if (exception instanceof MaxUploadSizeExceededException) {
            return response(ErrorCode.FILE_TOO_LARGE, null);
        }
        return response(ErrorCode.INVALID_PARAMETER, null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Result<Object>> unsupported(HttpMediaTypeNotSupportedException exception) {
        return response(ErrorCode.UNSUPPORTED_MEDIA_TYPE, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Object>> unexpected(Exception exception) {
        // AI 辅助修订（S5.5）：异常正文和嵌套原因可能包含查询参数。
        StackTraceElement[] frames = exception.getStackTrace();
        log.error("Unexpected exception type={} origin={}", exception.getClass().getSimpleName(),
            frames.length == 0 ? "unknown" : frames[0]);
        return response(ErrorCode.INTERNAL_ERROR, null);
    }

    private String sanitizeReason(String reason) {
        return (reason == null || reason.isBlank()) ? "参数格式不正确" : reason;
    }

    private ResponseEntity<Result<Object>> response(ErrorCode error, Object data) {
        return ResponseEntity.status(error.status())
            .body(Result.failure(error.name(), error.message(), data));
    }
}
