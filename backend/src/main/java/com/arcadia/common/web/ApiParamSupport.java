package com.arcadia.common.web;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.validation.FieldError;
import com.arcadia.common.validation.ValidationErrors;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.regex.Pattern;

// AI 辅助生成（S4.1）：遵循 S1.3 §2.3–2.4 与 S1.5 A03，严格解析正整数 ID、分页与 UTC 时间参数。
public final class ApiParamSupport {
    private static final Pattern CANONICAL_ID = Pattern.compile("^[1-9][0-9]{0,18}$");

    private ApiParamSupport() {}

    public static long parseId(String raw, String field) {
        if (raw == null || !CANONICAL_ID.matcher(raw).matches()) {
            throw invalidField(field, "ID 必须为无前导零的正整数字符串");
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException ex) {
            throw invalidField(field, "ID 超出合法范围");
        }
    }

    public static Long parseOptionalId(String raw, String field) {
        if (raw == null) {
            return null;
        }
        return parseId(raw, field);
    }

    public static void validatePagination(int page, int pageSize) {
        if (page < 1 || page > 10000) {
            throw invalidField("page", "页码必须在 1～10000 之间");
        }
        if (pageSize < 1 || pageSize > 100) {
            throw invalidField("pageSize", "每页数量必须在 1～100 之间");
        }
    }

    public static String normalizeOptionalKeyword(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.codePointCount(0, trimmed.length()) > 100) {
            throw invalidField("keyword", "搜索关键词最多 100 个字符");
        }
        return trimmed;
    }

    public static Instant parseOptionalUtcInstant(String raw, String field) {
        if (raw == null) {
            return null;
        }
        if (!raw.endsWith("Z") && !raw.endsWith("z")) {
            throw invalidField(field, "时间必须采用 ISO 8601 UTC 格式（以 Z 结尾）");
        }
        try {
            // 截断至微秒精度以与 MySQL DATETIME(6) 完全对齐，避免数据库静默四舍五入跨越边界（A03）
            return Instant.parse(raw).truncatedTo(ChronoUnit.MICROS);
        } catch (DateTimeParseException ex) {
            throw invalidField(field, "无效的 ISO 8601 UTC 时间");
        }
    }

    public static void validateTimeRange(Instant startAt, Instant endAt) {
        if (startAt != null && endAt != null && !startAt.isBefore(endAt)) {
            throw invalidField("endAt", "结束时间必须晚于开始时间");
        }
    }

    public static Instant nowUtc() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public static LocalDateTime toUtcDateTime(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant.truncatedTo(ChronoUnit.MICROS), ZoneOffset.UTC);
    }

    public static Instant toInstant(LocalDateTime utcDateTime) {
        return utcDateTime == null ? null : utcDateTime.toInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    }

    public static String escapeLike(String keyword) {
        if (keyword == null || keyword.isEmpty()) {
            return keyword;
        }
        return keyword
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
    }

    public static void assertNoRequestBody(jakarta.servlet.http.HttpServletRequest request) {
        if (request == null) {
            return;
        }
        if (request.getContentLengthLong() > 0) {
            throw new BusinessException(ErrorCode.INVALID_PARAMETER);
        }
        try {
            if (request.getInputStream().read() != -1) {
                throw new BusinessException(ErrorCode.INVALID_PARAMETER);
            }
        } catch (java.io.IOException ex) {
            throw new BusinessException(ErrorCode.INVALID_PARAMETER);
        }
    }

    public static BusinessException invalidField(String field, String reason) {
        return new BusinessException(
            ErrorCode.INVALID_PARAMETER,
            ErrorCode.INVALID_PARAMETER.message(),
            new ValidationErrors(List.of(new FieldError(field, reason)))
        );
    }
}
