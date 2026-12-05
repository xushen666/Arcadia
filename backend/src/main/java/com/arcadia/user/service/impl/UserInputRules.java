package com.arcadia.user.service.impl;

import com.arcadia.common.web.ApiParamSupport;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

// AI 辅助生成（S4.1）：User 模块内部共享的用户名、邮箱、昵称、密码校验与规范化规则（S1.3 §5.1）。
final class UserInputRules {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,30}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
        "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+$"
    );
    private static final int MAX_BCRYPT_BYTES = 72;

    private UserInputRules() {}

    static String normalizeAndValidateUsername(String raw) {
        if (raw == null || !USERNAME_PATTERN.matcher(raw).matches()) {
            throw ApiParamSupport.invalidField("username", "用户名须为 3～30 位 ASCII 字母、数字或下划线");
        }
        return raw.toLowerCase(Locale.ROOT);
    }

    static String normalizeAndValidateEmail(String raw) {
        if (raw == null) {
            throw ApiParamSupport.invalidField("email", "邮箱不能为空");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > 254 || !EMAIL_PATTERN.matcher(normalized).matches()) {
            throw ApiParamSupport.invalidField("email", "邮箱格式无效或超过 254 字符");
        }
        return normalized;
    }

    static String normalizeAndValidateNickname(String raw, String fallbackUsername) {
        if (raw == null) {
            return fallbackUsername;
        }
        String trimmed = raw.trim();
        int codePoints = trimmed.codePointCount(0, trimmed.length());
        if (codePoints < 1 || codePoints > 50) {
            throw ApiParamSupport.invalidField("nickname", "昵称须为 1～50 个字符");
        }
        return trimmed;
    }

    static void validateNewPassword(String password, String fieldName) {
        if (password == null) {
            throw ApiParamSupport.invalidField(fieldName, "密码不能为空");
        }
        int codePoints = password.codePointCount(0, password.length());
        int utf8Bytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (codePoints < 8 || utf8Bytes > MAX_BCRYPT_BYTES) {
            throw ApiParamSupport.invalidField(fieldName, "密码须至少 8 个字符且不超过 72 UTF-8 字节");
        }
    }

    static void validateLoginOrOldPassword(String password, String fieldName) {
        if (password == null || password.isEmpty()) {
            throw ApiParamSupport.invalidField(fieldName, "密码不能为空");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
            throw ApiParamSupport.invalidField(fieldName, "密码不能超过 72 UTF-8 字节");
        }
    }
}
