package com.arcadia.common.validation;

import java.util.List;

// AI 辅助生成（S4.1）：遵循 S1.3 §4.2 参数校验错误响应结构。
public record ValidationErrors(List<FieldError> fields) {
}
