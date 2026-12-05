package com.arcadia.trade.entity;
// AI 辅助生成（S4.4）：冻结的交易契约。
import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
@TableName("orders") public class Order {
    @TableId(type=IdType.AUTO) private Long id;
    public Long getId(){return id;}
    public void setId(Long v){this.id=v;}
    private String orderNo;
    public String getOrderNo(){return orderNo;}
    public void setOrderNo(String v){this.orderNo=v;}
    private Long userId;
    public Long getUserId(){return userId;}
    public void setUserId(Long v){this.userId=v;}
    private String requestId;
    public String getRequestId(){return requestId;}
    public void setRequestId(String v){this.requestId=v;}
    private BigDecimal totalAmount;
    public BigDecimal getTotalAmount(){return totalAmount;}
    public void setTotalAmount(BigDecimal v){this.totalAmount=v;}
    private Integer status;
    public Integer getStatus(){return status;}
    public void setStatus(Integer v){this.status=v;}
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt(){return createdAt;}
    public void setCreatedAt(LocalDateTime v){this.createdAt=v;}
    private LocalDateTime expiresAt;
    public LocalDateTime getExpiresAt(){return expiresAt;}
    public void setExpiresAt(LocalDateTime v){this.expiresAt=v;}
    private LocalDateTime completedAt;
    public LocalDateTime getCompletedAt(){return completedAt;}
    public void setCompletedAt(LocalDateTime v){this.completedAt=v;}
    private LocalDateTime cancelledAt;
    public LocalDateTime getCancelledAt(){return cancelledAt;}
    public void setCancelledAt(LocalDateTime v){this.cancelledAt=v;}
}
