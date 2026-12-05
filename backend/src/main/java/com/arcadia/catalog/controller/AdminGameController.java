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
@RequestMapping("/api/v1/admin/games")
public class AdminGameController {
    private final GameQueryService query;private final GameService games;
    public AdminGameController(GameQueryService query,GameService games){this.query=query;this.games=games;}
    @GetMapping public Result<PageResult<AdminGameCardVO>> list(HttpServletRequest request){return Result.success(query.adminList(CatalogRequestParams.adminGame(request)));}
    @PostMapping public ResponseEntity<Result<AdminGameDetailVO>> create(@RequestBody CreateGameDTO dto){return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(games.create(dto)));}
    @GetMapping("/{gameId}") public Result<AdminGameDetailVO> detail(@PathVariable String gameId,HttpServletRequest request){
        new CatalogRequestParams(request);return Result.success(query.adminDetail(parseId(gameId,"gameId")));
    }
    @PatchMapping("/{gameId}") public Result<AdminGameDetailVO> update(@PathVariable String gameId,@RequestBody UpdateGameDTO dto){return Result.success(games.update(parseId(gameId,"gameId"),dto));}
    @PatchMapping("/{gameId}/status") public Result<AdminGameDetailVO> status(@PathVariable String gameId,@RequestBody UpdateGameStatusDTO dto){return Result.success(games.status(parseId(gameId,"gameId"),dto));}
    @PutMapping("/{gameId}/terms") public Result<AdminGameDetailVO> terms(@PathVariable String gameId,@RequestBody UpdateGameTermsDTO dto){return Result.success(games.terms(parseId(gameId,"gameId"),dto));}
    @DeleteMapping("/{gameId}") public Result<Void> archive(@PathVariable String gameId,HttpServletRequest request){
        ApiParamSupport.assertNoRequestBody(request);games.archive(parseId(gameId,"gameId"));return Result.success(null);
    }
}
