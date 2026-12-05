package com.arcadia.catalog.service;
import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.vo.AdminPromotionVO;
import com.arcadia.common.result.PageResult;
// AI 辅助生成（S4.2）。
public interface PromotionService {
    PageResult<AdminPromotionVO> list(PromotionQueryDTO query);
    AdminPromotionVO create(CreatePromotionDTO dto);
    AdminPromotionVO update(long id,UpdatePromotionDTO dto);
}
