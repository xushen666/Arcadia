package com.arcadia.catalog.dto;
import com.arcadia.catalog.enums.TermType;
// AI 辅助生成（S4.2）。
public record AdminTermQueryDTO(TermType type,String keyword,int page,int pageSize,String sortBy) {}
