package com.arcadia.user.vo;

import com.arcadia.common.json.IdStringSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

// AI 辅助生成（S4.1）：对应 S1.3 §4.32 CustomerBrief（供后台订单只读投影复用）。
public record CustomerBriefVO(
    @JsonSerialize(using = IdStringSerializer.class)
    Long id,
    String username,
    String nickname
) {
}
