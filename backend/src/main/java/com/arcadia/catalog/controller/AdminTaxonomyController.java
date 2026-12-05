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
@RequestMapping("/api/v1/admin/taxonomy")
public class AdminTaxonomyController {
    private final TaxonomyService taxonomy;
    public AdminTaxonomyController(TaxonomyService taxonomy){this.taxonomy=taxonomy;}
    @GetMapping public Result<PageResult<AdminTermVO>> list(HttpServletRequest request){return Result.success(taxonomy.adminList(CatalogRequestParams.adminTerm(request)));}
    @PostMapping public ResponseEntity<Result<AdminTermVO>> create(@RequestBody CreateTermDTO dto){return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(taxonomy.create(dto)));}
    @PatchMapping("/{termId}") public Result<AdminTermVO> update(@PathVariable String termId,@RequestBody UpdateTermDTO dto){return Result.success(taxonomy.update(parseId(termId,"termId"),dto));}
    @DeleteMapping("/{termId}") public Result<Void> delete(@PathVariable String termId,HttpServletRequest request){
        ApiParamSupport.assertNoRequestBody(request);taxonomy.delete(parseId(termId,"termId"));return Result.success(null);
    }
}
