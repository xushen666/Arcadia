package com.arcadia.notification.dto;
// AI 辅助生成（S4.5）：按 S1.5 A01 有限邮件周期及租约协议。
import java.time.LocalDateTime;import com.arcadia.notification.enums.EmailStatus;
public record EmailTaskQueryDTO(String orderNo,EmailStatus status,LocalDateTime startAt,LocalDateTime endAt,int page,int pageSize,String sortBy){}
