package com.arcadia.notification.controller;
// AI 辅助生成（S4.5）：按 S1.5 A01 有限邮件周期及租约协议。
import com.arcadia.notification.service.EmailTaskService;
import com.arcadia.notification.dto.EmailTaskQueryDTO;
import com.arcadia.notification.enums.EmailStatus;
import com.arcadia.notification.vo.*;
import com.arcadia.common.result.*;
import com.arcadia.common.web.*;
import com.arcadia.user.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import static com.arcadia.common.web.ApiParamSupport.*;
@RestController @RequestMapping("/api/v1/admin/email-tasks")
public class AdminEmailTaskController{
    private final EmailTaskService tasks;public AdminEmailTaskController(EmailTaskService tasks){this.tasks=tasks;}
    @GetMapping public Result<PageResult<EmailTaskVO>> list(HttpServletRequest r){
        var q=new QueryParams(r,"orderNo","status","startAt","endAt","page","pageSize","sortBy");
        var start=q.time("startAt");var end=q.time("endAt");q.range(start,end);
        String no=q.one("orderNo");if(no!=null&&(no.isBlank()||no.length()>40))throw invalidField("orderNo","订单号长度须为 1～40");
        return Result.success(tasks.list(new EmailTaskQueryDTO(no,q.enumeration("status",EmailStatus.class),start,end,q.page(),q.size(),q.sort("CREATED_AT","CREATED_AT","UPDATED_AT"))));
    }
    @GetMapping("/{taskId}") public Result<EmailTaskDetailVO> detail(@PathVariable String taskId,HttpServletRequest r){new QueryParams(r);return Result.success(tasks.detail(parseId(taskId,"taskId")));}
    @PostMapping("/{taskId}/retry") public Result<EmailTaskVO> retry(@PathVariable String taskId,HttpServletRequest r){new QueryParams(r);return Result.success(tasks.retry(parseId(taskId,"taskId"),AuthenticatedUser.requireCurrent().id()));}
}
