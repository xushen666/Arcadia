package com.arcadia.common.validation;

// AI 辅助生成（S4.1）：遵循 S1.3 §4.3，仅返回字段路径与脱敏原因，不回显密码或令牌。
public record FieldError(String field, String reason) {
}
