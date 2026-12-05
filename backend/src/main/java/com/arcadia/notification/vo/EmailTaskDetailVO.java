package com.arcadia.notification.vo;
// AI 辅助生成（S4.5）：按 S1.5 A01 有限邮件周期及租约协议。
import java.time.Instant;import com.arcadia.notification.enums.*;
public record EmailTaskDetailVO(String id,EmailStatus status,Instant sentAt,String orderNo,EmailType emailType,String recipient,int retryCount,Instant nextRetryAt,String lastError,Instant createdAt,Instant updatedAt,EmailContentVO content){}
