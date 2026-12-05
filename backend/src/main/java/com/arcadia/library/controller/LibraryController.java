package com.arcadia.library.controller;
// AI 辅助生成（S4.3）：沿用冻结的业务契约。
import java.time.*;
import java.util.*;
import com.arcadia.common.result.*;
import com.arcadia.catalog.vo.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.library.vo.*;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.ApiParamSupport;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import com.arcadia.user.security.AuthenticatedUser;
import com.arcadia.common.web.QueryParams;
import com.arcadia.library.service.*;
import com.arcadia.library.dto.*;
@RestController @RequestMapping("/api/v1/me/library")
public class LibraryController {
    private final LibraryService library;public LibraryController(LibraryService library){this.library=library;}
    @GetMapping public Result<PageResult<LibraryItemVO>> list(HttpServletRequest request){
        var q=new QueryParams(request,"keyword","categoryIds","page","pageSize","sortBy");
        List<Long> categories;try{categories=q.ids("categoryIds",20,false);}catch(BusinessException e){throw error(ErrorCode.INVALID_TERM);}
        return Result.success(library.list(AuthenticatedUser.requireCurrent().id(),new LibraryQueryDTO(q.keyword(),categories,q.page(),q.size(),q.sort("ACQUIRED_AT","ACQUIRED_AT","NAME"))));
    }
    @GetMapping("/{gameId}") public Result<LibraryDetailVO> detail(@PathVariable String gameId,HttpServletRequest request){
        new QueryParams(request);return Result.success(library.detail(AuthenticatedUser.requireCurrent().id(),ApiParamSupport.parseId(gameId,"gameId")));
    }
}
