package com.arcadia.catalog.vo;
import com.arcadia.catalog.enums.*;
import java.time.*;
import java.util.List;
// AI 辅助生成（S4.2）：HTTP 白名单投影，ID 和金额均为字符串。
public record RelatedGameVO(String id, String name, String coverUrl, GameStatus status, String originalPrice, String currentPrice, int discountPercent) {}
