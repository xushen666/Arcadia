package com.arcadia.notification.task;
// AI 辅助生成（S4.5）：按 S1.5 A01 有限邮件周期及租约协议。
import com.arcadia.notification.service.*;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.slf4j.LoggerFactory;
@Component @Profile("!test") public class EmailDispatchTask {
    private final EmailTaskService tasks;private final EmailSendService sender;
    public EmailDispatchTask(EmailTaskService tasks,EmailSendService sender){this.tasks=tasks;this.sender=sender;}
    @Scheduled(fixedDelayString="${arcadia.notification.poll-interval-ms:15000}") public void dispatch(){
        if(!sender.ready())return;
        tasks.recoverExpired();
        for(var candidate:tasks.due())try{
            long delay=sender.reserveBudget(candidate.getRecipient());if(delay>0){tasks.defer(candidate.getId(),delay);continue;}
            var claimed=tasks.claim(candidate.getId());if(claimed==null)continue;
            // claim 的短事务已提交，此处才进行网络发送。
            var outcome=sender.send(claimed);
            boolean updated=outcome.accepted()?tasks.sent(claimed.getId(),claimed.getClaimToken()):tasks.failed(claimed.getId(),claimed.getClaimToken(),outcome.reason(),outcome.permanent());
            if(!updated)LoggerFactory.getLogger(getClass()).warn("Email claim no longer valid taskId={}",claimed.getId());
        }catch(RuntimeException e){LoggerFactory.getLogger(getClass()).warn("Email dispatch failed taskId={} type={}",candidate.getId(),e.getClass().getSimpleName());}
    }
}
