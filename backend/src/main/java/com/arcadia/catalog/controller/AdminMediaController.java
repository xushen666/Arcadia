package com.arcadia.catalog.controller;

import com.arcadia.catalog.dto.*;
import com.arcadia.catalog.enums.*;
import com.arcadia.catalog.service.*;
import com.arcadia.catalog.vo.*;
import com.arcadia.common.result.*;
import com.arcadia.common.web.ApiParamSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.util.WebUtils;
import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import static com.arcadia.common.web.ApiParamSupport.parseId;
// AI 辅助生成（S4.2）：严格遵循 S1.3 的目录接口及权限，由 SecurityConfig 统一鉴权。
@RestController
@RequestMapping("/api/v1/admin/games/{gameId}/media")
public class AdminMediaController {
    private final GameMediaService media;
    public AdminMediaController(GameMediaService media){this.media=media;}
    @PostMapping(consumes=org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE) public ResponseEntity<Result<MediaVO>> create(
            @PathVariable String gameId,@RequestParam com.arcadia.catalog.enums.MediaType mediaType,@RequestParam int sortOrder,@RequestPart("file") MultipartFile file,HttpServletRequest request){
        validateParts(request,Set.of("mediaType","sortOrder"));
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(media.create(parseId(gameId,"gameId"),mediaType,sortOrder,file)));
    }
    @PutMapping(value="/{mediaId}",consumes=org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE) public Result<MediaVO> replace(
            @PathVariable String gameId,@PathVariable String mediaId,@RequestPart("file") MultipartFile file,HttpServletRequest request){
        validateParts(request,Set.of());
        return Result.success(media.replace(parseId(gameId,"gameId"),parseId(mediaId,"mediaId"),file));
    }
    @PutMapping("/order") public Result<List<MediaVO>> reorder(@PathVariable String gameId,@RequestBody UpdateMediaOrderDTO dto){return Result.success(media.reorder(parseId(gameId,"gameId"),dto));}
    @DeleteMapping("/{mediaId}") public Result<Void> delete(@PathVariable String gameId,@PathVariable String mediaId,HttpServletRequest request){
        ApiParamSupport.assertNoRequestBody(request);media.delete(parseId(gameId,"gameId"),parseId(mediaId,"mediaId"));return Result.success(null);
    }
    private void validateParts(HttpServletRequest request,Set<String> fields){
        MultipartHttpServletRequest multipart=WebUtils.getNativeRequest(request,MultipartHttpServletRequest.class);
        if(multipart==null
                || !multipart.getMultiFileMap().keySet().equals(Set.of("file"))
                || multipart.getFiles("file").size()!=1
                || !request.getParameterMap().keySet().equals(fields))
            throw new BusinessException(ErrorCode.INVALID_PARAMETER);
        for(String field:fields)if(request.getParameterValues(field).length!=1)
            throw new BusinessException(ErrorCode.INVALID_PARAMETER);
    }
}
