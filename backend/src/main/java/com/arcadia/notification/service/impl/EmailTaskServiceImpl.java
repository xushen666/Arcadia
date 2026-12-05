package com.arcadia.notification.service.impl;
// AI 辅助生成（S4.5）：按 S1.5 A01 有限邮件周期及租约协议。
import com.arcadia.notification.entity.EmailTask;
import com.arcadia.notification.mapper.EmailTaskMapper;
import com.arcadia.notification.service.EmailTaskService;
import com.arcadia.notification.vo.*;
import com.arcadia.notification.enums.*;
import com.arcadia.notification.dto.EmailTaskQueryDTO;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.common.result.PageResult;
import com.arcadia.common.exception.*;
import com.arcadia.infrastructure.redis.*;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.LoggerFactory;
import java.time.*;
import java.util.*;
import java.util.function.ToLongFunction;
import static com.arcadia.common.web.ApiParamSupport.toInstant;
@Service public class EmailTaskServiceImpl implements EmailTaskService {
    private final EmailTaskMapper mapper;private final JsonMapper json;private final RateLimiter limiter;
    private final TransactionTemplate tx;private final long leaseSeconds;
    public EmailTaskServiceImpl(EmailTaskMapper mapper,JsonMapper json,RateLimiter limiter,TransactionTemplate tx,@Value("${arcadia.notification.lease-seconds:120}") long leaseSeconds){
        this.mapper=mapper;this.json=json;this.limiter=limiter;this.tx=tx;this.leaseSeconds=Math.max(60,leaseSeconds);
    }
    private static LocalDateTime now(){return ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc());}
    private static BusinessException error(ErrorCode code){return new BusinessException(code);}
    private static String safeReason(String reason){
        return switch(reason==null?"":reason){
            case "SMTP_TEMPORARY_FAILURE","MAIL_CONFIGURATION_ERROR","INVALID_CONTENT","LEASE_EXPIRED","SMTP_PERMANENT_FAILURE"->reason;
            default->"SMTP_TEMPORARY_FAILURE";
        };
    }
    private EmailContentVO content(EmailTask e){return json.readValue(e.getPayload(),EmailContentVO.class);}
    @Override @Transactional(propagation=Propagation.MANDATORY) public void enqueue(long orderId,String recipient,EmailContentVO content){
        EmailTask task=new EmailTask();task.setOrderId(orderId);task.setEmailType(0);task.setRecipient(recipient);task.setPayload(json.writeValueAsString(content));
        task.setStatus(0);task.setRetryCount(0);var n=now();task.setNextRetryAt(n);task.setCreatedAt(n);task.setUpdatedAt(n);mapper.insert(task);
    }
    @Override public EmailTaskBriefVO brief(long orderId){var e=mapper.byOrder(orderId);return e==null?null:new EmailTaskBriefVO(e.getId().toString(),EmailStatus.fromCode(e.getStatus()),toInstant(e.getSentAt()));}
    private EmailTask require(long id,boolean lock){var e=lock?mapper.lock(id):mapper.selectById(id);if(e==null)throw error(ErrorCode.EMAIL_TASK_NOT_FOUND);return e;}
    private EmailTaskVO view(EmailTask e){return new EmailTaskVO(e.getId().toString(),EmailStatus.fromCode(e.getStatus()),toInstant(e.getSentAt()),content(e).orderNo(),EmailType.PURCHASE_CONFIRMATION,e.getRecipient(),e.getRetryCount(),toInstant(e.getNextRetryAt()),e.getLastError()==null?null:safeReason(e.getLastError()),toInstant(e.getCreatedAt()),toInstant(e.getUpdatedAt()));}
    @Override @Transactional(readOnly=true) public PageResult<EmailTaskVO> list(EmailTaskQueryDTO q){
        var p=mapper.page(new Page<EmailTask>(q.page(),q.pageSize()),q.orderNo(),q.status()==null?null:q.status().code(),q.startAt(),q.endAt(),q.sortBy());
        return new PageResult<>(p.getRecords().stream().map(this::view).toList(),p.getTotal(),q.page(),q.pageSize(),p.getPages());
    }
    @Override public EmailTaskDetailVO detail(long id){var e=require(id,false);var v=view(e);return new EmailTaskDetailVO(v.id(),v.status(),v.sentAt(),v.orderNo(),v.emailType(),v.recipient(),v.retryCount(),v.nextRetryAt(),v.lastError(),v.createdAt(),v.updatedAt(),content(e));}
    // 使用显式 set(null)，避免 ORM 忽略 null 破坏状态 CHECK。
    private void saveState(EmailTask e){mapper.update(null,new LambdaUpdateWrapper<EmailTask>().eq(EmailTask::getId,e.getId())
        .set(EmailTask::getStatus,e.getStatus()).set(EmailTask::getRetryCount,e.getRetryCount())
        .set(EmailTask::getNextRetryAt,e.getNextRetryAt()).set(EmailTask::getLeaseUntil,e.getLeaseUntil())
        .set(EmailTask::getClaimToken,e.getClaimToken()).set(EmailTask::getLastError,e.getLastError())
        .set(EmailTask::getSentAt,e.getSentAt()).set(EmailTask::getUpdatedAt,now()));}
    private void release(EmailTask e){e.setClaimToken(null);e.setLeaseUntil(null);}
    private void failCycle(EmailTask e,String reason,boolean permanent,LocalDateTime n){
        release(e);e.setLastError(safeReason(reason));e.setSentAt(null);
        if(permanent||e.getRetryCount()>=3){e.setStatus(3);e.setNextRetryAt(null);}
        else{e.setStatus(0);e.setNextRetryAt(n.plusMinutes(new long[]{1,5,15}[e.getRetryCount()]));}
        e.setUpdatedAt(n);saveState(e);
    }
    @Override public EmailTaskVO retry(long id,long adminId){
        // 管理员预算及任务预算均在 Redis 原子计数；失败时不进入任务更新。
        var existing=require(id,false);if(existing.getStatus()!=3)throw error(ErrorCode.EMAIL_TASK_STATE_CONFLICT);
        limiter.incrementAndCheck(RedisKey.emailRetryAdmin(adminId),10,Duration.ofMinutes(15),ErrorCode.SERVICE_UNAVAILABLE);
        limiter.incrementAndCheck(RedisKey.emailRetryTask(id),1,Duration.ofMinutes(15),ErrorCode.SERVICE_UNAVAILABLE);
        return tx.execute(s->{var e=require(id,true);if(e.getStatus()!=3)throw error(ErrorCode.EMAIL_TASK_STATE_CONFLICT);
            LoggerFactory.getLogger(getClass()).info("Email retry cycle reset taskId={} previousReason={}",id,safeReason(e.getLastError()));
            e.setStatus(0);e.setRetryCount(0);e.setLastError(null);release(e);e.setSentAt(null);e.setNextRetryAt(now());e.setUpdatedAt(now());saveState(e);return view(e);
        });
    }
    @Override public List<EmailTask> due(){return mapper.due(now());}
    @Override public EmailTask claim(long id,ToLongFunction<String> reserveBudget){
        return tx.execute(s->{
            var e=mapper.lock(id);
            var n=now();
            if(e==null||e.getStatus()!=0||e.getNextRetryAt().isAfter(n))return null;
            boolean first=e.getRetryCount()==0&&e.getLastError()==null;
            if(!first&&e.getRetryCount()>=3){failCycle(e,"SMTP_TEMPORARY_FAILURE",true,n);return null;}

            // AI 辅助修订：只为持锁且可领取的任务扣预算。延期保留原重试次数及错误标记。
            long delay=reserveBudget.applyAsLong(e.getRecipient());
            n=now();
            if(delay>0){
                e.setNextRetryAt(n.plusSeconds(delay));
                saveState(e);
                return null;
            }
            if(!first)e.setRetryCount(e.getRetryCount()+1);
            e.setStatus(1);
            e.setClaimToken(UUID.randomUUID().toString());
            e.setLeaseUntil(n.plusSeconds(leaseSeconds));
            e.setNextRetryAt(null);
            e.setUpdatedAt(n);
            saveState(e);
            return e;
        });
    }
    private boolean held(EmailTask e,String token,LocalDateTime n){return e!=null&&e.getStatus()==1&&token!=null&&token.equals(e.getClaimToken())&&n.isBefore(e.getLeaseUntil());}
    @Override public boolean sent(long id,String token){
        return Boolean.TRUE.equals(tx.execute(s->{var e=mapper.lock(id);var n=now();if(!held(e,token,n))return false;
            release(e);e.setStatus(2);e.setSentAt(n);e.setLastError(null);e.setNextRetryAt(null);e.setUpdatedAt(n);saveState(e);return true;}));
    }
    @Override public boolean failed(long id,String token,String reason,boolean permanent){
        return Boolean.TRUE.equals(tx.execute(s->{var e=mapper.lock(id);var n=now();if(!held(e,token,n))return false;failCycle(e,reason,permanent,n);return true;}));
    }
    @Override public void recoverExpired(){
        for(long id:mapper.expired(now()))try{tx.executeWithoutResult(s->{var e=mapper.lock(id);var n=now();if(e!=null&&e.getStatus()==1&&!e.getLeaseUntil().isAfter(n))failCycle(e,"LEASE_EXPIRED",false,n);});}
        catch(RuntimeException e){LoggerFactory.getLogger(getClass()).warn("Email lease recovery failed taskId={} type={}",id,e.getClass().getSimpleName());}
    }
}
