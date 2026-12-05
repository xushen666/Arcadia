package com.arcadia.trade.entity;
// AI 辅助生成（S4.4）：冻结的交易契约。
import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
@TableName("payments") public class Payment {
    @TableId(type=IdType.AUTO) private Long id;
    public Long getId(){return id;}
    public void setId(Long v){this.id=v;}
    private String paymentNo;
    public String getPaymentNo(){return paymentNo;}
    public void setPaymentNo(String v){this.paymentNo=v;}
    private Long orderId;
    public Long getOrderId(){return orderId;}
    public void setOrderId(Long v){this.orderId=v;}
    private Integer paymentMethod;
    public Integer getPaymentMethod(){return paymentMethod;}
    public void setPaymentMethod(Integer v){this.paymentMethod=v;}
    private BigDecimal amount;
    public BigDecimal getAmount(){return amount;}
    public void setAmount(BigDecimal v){this.amount=v;}
    private LocalDateTime paidAt;
    public LocalDateTime getPaidAt(){return paidAt;}
    public void setPaidAt(LocalDateTime v){this.paidAt=v;}
}
