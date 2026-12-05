package com.arcadia.notification.service;
// AI 辅助生成（S4.4）：冻结的交易契约。
import com.arcadia.notification.vo.*;
public interface EmailTaskService { void enqueue(long orderId,String recipient,EmailContentVO content); EmailTaskBriefVO brief(long orderId); }
