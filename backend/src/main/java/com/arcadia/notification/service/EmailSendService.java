package com.arcadia.notification.service;
// AI 辅助生成（S4.5）：按 S1.5 A01 有限邮件周期及租约协议。
import com.arcadia.notification.entity.EmailTask;
public interface EmailSendService {
    record Outcome(boolean accepted,boolean permanent,String reason){}
    boolean ready();
    long reserveBudget(String recipient);
    Outcome send(EmailTask task);
}
