package com.arcadia.operation.controller;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
import com.arcadia.operation.dto.*;import com.arcadia.operation.vo.*;import com.arcadia.operation.service.*;import com.arcadia.operation.enums.*;import com.arcadia.common.web.QueryParams;import com.arcadia.common.result.*;import jakarta.servlet.http.HttpServletRequest;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/admin/activity-logs") public class ActivityLogController{
    private final ActivityLogService logs;public ActivityLogController(ActivityLogService logs){this.logs=logs;}
    @GetMapping public Result<PageResult<ActivityLogVO>> list(HttpServletRequest r){var q=new QueryParams(r,"userId","gameId","actionType","startAt","endAt","page","pageSize","sortBy");var start=q.time("startAt");var end=q.time("endAt");q.range(start,end);q.sort("CREATED_AT","CREATED_AT");return Result.success(logs.list(new ActivityLogQueryDTO(q.id("userId"),q.id("gameId"),q.enumeration("actionType",ActivityType.class),start,end,q.page(),q.size())));}
}
