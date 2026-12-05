package com.arcadia.catalog.service;
import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.enums.TermType;
import com.arcadia.catalog.vo.*;
import com.arcadia.common.result.PageResult;
import java.util.List;
// AI 辅助生成（S4.2）。
public interface TaxonomyService {
    List<TermVO> list(TermType type);
    PageResult<AdminTermVO> adminList(AdminTermQueryDTO query);
    AdminTermVO create(CreateTermDTO dto);
    AdminTermVO update(long id,UpdateTermDTO dto);
    void delete(long id);
    void validateTerms(List<Long> categories,List<Long> tags,boolean lock);
}
