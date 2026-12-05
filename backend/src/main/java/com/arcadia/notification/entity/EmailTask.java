package com.arcadia.notification.entity;
// AI 辅助生成（S4.4）：冻结的交易契约。
import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
@TableName("email_tasks") public class EmailTask {
    @TableId(type=IdType.AUTO) private Long id;
    public Long getId(){return id;}
    public void setId(Long v){this.id=v;}
    private Long orderId;
    public Long getOrderId(){return orderId;}
    public void setOrderId(Long v){this.orderId=v;}
    private Integer emailType;
    public Integer getEmailType(){return emailType;}
    public void setEmailType(Integer v){this.emailType=v;}
    private String recipient;
    public String getRecipient(){return recipient;}
    public void setRecipient(String v){this.recipient=v;}
    private String payload;
    public String getPayload(){return payload;}
    public void setPayload(String v){this.payload=v;}
    private Integer status;
    public Integer getStatus(){return status;}
    public void setStatus(Integer v){this.status=v;}
    private Integer retryCount;
    public Integer getRetryCount(){return retryCount;}
    public void setRetryCount(Integer v){this.retryCount=v;}
    private LocalDateTime nextRetryAt;
    public LocalDateTime getNextRetryAt(){return nextRetryAt;}
    public void setNextRetryAt(LocalDateTime v){this.nextRetryAt=v;}
    private LocalDateTime leaseUntil;
    public LocalDateTime getLeaseUntil(){return leaseUntil;}
    public void setLeaseUntil(LocalDateTime v){this.leaseUntil=v;}
    private String claimToken;
    public String getClaimToken(){return claimToken;}
    public void setClaimToken(String v){this.claimToken=v;}
    private String lastError;
    public String getLastError(){return lastError;}
    public void setLastError(String v){this.lastError=v;}
    private LocalDateTime sentAt;
    public LocalDateTime getSentAt(){return sentAt;}
    public void setSentAt(LocalDateTime v){this.sentAt=v;}
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt(){return createdAt;}
    public void setCreatedAt(LocalDateTime v){this.createdAt=v;}
    private LocalDateTime updatedAt;
    public LocalDateTime getUpdatedAt(){return updatedAt;}
    public void setUpdatedAt(LocalDateTime v){this.updatedAt=v;}
}
