package com.arcadia.notification.service;
// AI 辅助生成（S4.5）：按 S1.5 A01 有限邮件周期及租约协议。
import com.arcadia.notification.vo.*;
import com.arcadia.notification.dto.EmailTaskQueryDTO;
import com.arcadia.notification.entity.EmailTask;
import com.arcadia.common.result.PageResult;
import java.util.List;
import java.util.function.ToLongFunction;
public interface EmailTaskService {
    void enqueue(long orderId,String recipient,EmailContentVO content); EmailTaskBriefVO brief(long orderId);
    PageResult<EmailTaskVO> list(EmailTaskQueryDTO q); EmailTaskDetailVO detail(long id);
    EmailTaskVO retry(long id,long adminId);
    List<EmailTask> due();
    EmailTask claim(long id,ToLongFunction<String> reserveBudget);
    boolean sent(long id,String token);boolean failed(long id,String token,String reason,boolean permanent);
    void recoverExpired();
}
