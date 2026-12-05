package com.arcadia.catalog.dto;
import com.arcadia.catalog.enums.PromotionPhase;
// AI 辅助生成（S4.2）。
public record PromotionQueryDTO(Long gameId,String keyword,Boolean enabled,PromotionPhase phase,int page,int pageSize,String sortBy) {}
