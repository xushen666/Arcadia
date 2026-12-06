package com.arcadia.common.exception;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

// AI 辅助生成（S5.5）：验证通用异常响应和日志均不包含内部异常正文。
@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {
    @Test
    void retainsExceptionTypeAndOriginWithoutInternalDetails(CapturedOutput output) {
        var failure = new IllegalStateException("test-internal-details",
            new RuntimeException("test-nested-details"));

        var response = new GlobalExceptionHandler().unexpected(failure);

        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody()).isEqualTo(com.arcadia.common.result.Result.failure(
            ErrorCode.INTERNAL_ERROR.name(), ErrorCode.INTERNAL_ERROR.message(), null));
        assertThat(output.getAll()).contains("type=IllegalStateException", "origin=")
            .doesNotContain("test-internal-details", "test-nested-details");
    }
}
