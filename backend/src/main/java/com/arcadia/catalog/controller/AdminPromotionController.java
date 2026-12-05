package com.arcadia.catalog.controller;

import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.catalog.service.*;
import com.arcadia.catalog.vo.*;
import com.arcadia.common.result.*;
import com.arcadia.common.web.ApiParamSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import static com.arcadia.common.web.ApiParamSupport.parseId;
// AI 辅助生成（S4.2）：严格遵循 S1.3 的目录接口及权限，由 SecurityConfig 统一鉴权。
@RestController
@RequestMapping("/api/v1/admin/promotions")
public class AdminPromotionController {
    private final PromotionService promotions;
    public AdminPromotionController(PromotionService promotions){this.promotions=promotions;}
    @GetMapping public Result<PageResult<AdminPromotionVO>> list(HttpServletRequest request){return Result.success(promotions.list(CatalogRequestParams.promotion(request)));}
    @PostMapping public ResponseEntity<Result<AdminPromotionVO>> create(@RequestBody CreatePromotionDTO dto){return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(promotions.create(dto)));}
    @PatchMapping("/{promotionId}") public Result<AdminPromotionVO> update(@PathVariable String promotionId,@RequestBody UpdatePromotionDTO dto){return Result.success(promotions.update(parseId(promotionId,"promotionId"),dto));}
}
