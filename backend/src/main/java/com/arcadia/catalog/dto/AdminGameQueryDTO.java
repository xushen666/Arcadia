package com.arcadia.catalog.dto;
import com.arcadia.catalog.enums.GameStatus;
import java.util.List;
// AI 辅助生成（S4.2）。
public record AdminGameQueryDTO(String keyword,GameStatus status,List<Long> categoryIds,List<Long> tagIds,
    int page,int pageSize,String sortBy) {}
