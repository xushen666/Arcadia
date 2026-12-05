package com.arcadia.notification.service.impl;
// AI 辅助生成（S4.4）：冻结的交易契约。
import com.arcadia.notification.entity.EmailTask;
import com.arcadia.notification.mapper.EmailTaskMapper;
import com.arcadia.notification.service.EmailTaskService;
import com.arcadia.notification.vo.*;
import com.arcadia.notification.enums.EmailStatus;
import com.arcadia.common.web.ApiParamSupport;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service public class EmailTaskServiceImpl implements EmailTaskService {
    private final EmailTaskMapper mapper;private final JsonMapper json;
    public EmailTaskServiceImpl(EmailTaskMapper mapper,JsonMapper json){this.mapper=mapper;this.json=json;}
    @Override @Transactional(propagation=Propagation.MANDATORY) public void enqueue(long orderId,String recipient,EmailContentVO content){
        EmailTask task=new EmailTask();task.setOrderId(orderId);task.setEmailType(0);task.setRecipient(recipient);task.setPayload(json.writeValueAsString(content));
        task.setStatus(0);task.setRetryCount(0);var now=ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc());task.setNextRetryAt(now);task.setCreatedAt(now);task.setUpdatedAt(now);mapper.insert(task);
    }
    @Override public EmailTaskBriefVO brief(long orderId){var e=mapper.byOrder(orderId);return e==null?null:new EmailTaskBriefVO(e.getId().toString(),EmailStatus.fromCode(e.getStatus()),ApiParamSupport.toInstant(e.getSentAt()));}
}
