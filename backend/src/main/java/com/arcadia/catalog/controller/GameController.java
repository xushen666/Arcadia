package com.arcadia.catalog.controller;
import com.arcadia.user.security.AuthenticatedUser;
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
@RequestMapping("/api/v1/games")
public class GameController {
    private final GameQueryService query;
    public GameController(GameQueryService query){this.query=query;}
    @GetMapping public Result<PageResult<GameCardVO>> list(HttpServletRequest request){
        return Result.success(query.list(CatalogRequestParams.game(request)));
    }
    @GetMapping("/{gameId}") public Result<GameDetailVO> detail(@PathVariable String gameId,HttpServletRequest request){
        new CatalogRequestParams(request);
        AuthenticatedUser user=AuthenticatedUser.currentOrNull();
        return Result.success(query.detail(parseId(gameId,"gameId"),user==null?null:user.id()));
    }
}
