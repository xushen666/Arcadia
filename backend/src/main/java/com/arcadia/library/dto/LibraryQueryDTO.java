package com.arcadia.library.dto;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import java.util.List;
public record LibraryQueryDTO(String keyword,List<Long> categoryIds,int page,int pageSize,String sortBy) {}
