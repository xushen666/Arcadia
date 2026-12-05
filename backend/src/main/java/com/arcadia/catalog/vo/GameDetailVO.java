package com.arcadia.catalog.vo;
import com.arcadia.catalog.enums.*;
import java.time.*;
import java.util.List;
// AI 辅助生成（S4.2）：HTTP 白名单投影，ID 和金额均为字符串。
public record GameDetailVO(String id, String name, String coverUrl, String originalPrice, String currentPrice, int discountPercent, List<TermVO> categories, List<TermVO> tags, LocalDate releaseDate, String shortDescription, String description, String developer, String publisher, String platforms, String languages, String minimumRequirements, String recommendedRequirements, String heroUrl, List<MediaVO> screenshots, PromotionViewVO promotion) {}
