package com.arcadia.catalog.dto;
import java.math.BigDecimal;
import java.util.List;
// AI 辅助生成（S4.2）。
public record GameQueryDTO(String keyword,List<Long> categoryIds,List<Long> tagIds,BigDecimal minPrice,
    BigDecimal maxPrice,boolean discountOnly,boolean freeOnly,int page,int pageSize,String sortBy) {}
