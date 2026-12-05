package com.arcadia.notification.vo;
// AI 辅助生成（S4.4）：冻结的交易契约。
import java.time.Instant;import com.arcadia.notification.enums.EmailStatus;
public record EmailTaskBriefVO(String id,EmailStatus status,Instant sentAt){}
