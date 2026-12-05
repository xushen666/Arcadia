package com.arcadia.trade.task;
// AI 辅助生成（S4.4）。
import com.arcadia.trade.service.OrderService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component @org.springframework.context.annotation.Profile("!test") public class OrderExpirationTask{
    private final OrderService orders;public OrderExpirationTask(OrderService orders){this.orders=orders;}
    @Scheduled(fixedDelayString="${arcadia.trade.expiration-interval-ms:60000}") public void expire(){orders.expireBatch();}
}
