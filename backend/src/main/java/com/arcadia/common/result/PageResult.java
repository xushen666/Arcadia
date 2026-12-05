package com.arcadia.common.result;

import java.util.List;

// AI 辅助生成（S3）：分页 data 契约，不直接暴露 ORM 分页模型。
public record PageResult<T>(List<T> items, long total, int page, int pageSize, long totalPages) {
}
