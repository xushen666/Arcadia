package com.arcadia.trade.service.impl;
// AI 辅助生成（S4.4）。
import java.time.*;
import java.math.*;
import java.util.*;
import com.arcadia.trade.dto.*;
import com.arcadia.trade.vo.*;
import com.arcadia.trade.entity.*;
import com.arcadia.trade.enums.*;
import com.arcadia.common.result.PageResult;
import com.arcadia.common.exception.*;
import com.arcadia.common.web.*;
import static com.arcadia.catalog.service.impl.CatalogRules.*;
import static com.arcadia.common.web.ApiParamSupport.toInstant;
import com.arcadia.trade.service.*;
import com.arcadia.trade.mapper.*;
import com.arcadia.catalog.service.*;
import com.arcadia.catalog.entity.Game;
import com.arcadia.catalog.enums.GameStatus;
import com.arcadia.library.service.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.arcadia.catalog.mapper.GameMapper;
import com.arcadia.user.mapper.UserMapper;
import com.arcadia.notification.service.EmailTaskService;
@Service public class OrderQueryServiceImpl implements OrderQueryService{
    private final OrderMapper orders;private final OrderItemMapper items;private final PaymentMapper payments;
    private final GameMapper games;private final LibraryService library;private final UserMapper users;private final EmailTaskService email;
    public OrderQueryServiceImpl(OrderMapper orders,OrderItemMapper items,PaymentMapper payments,GameMapper games,LibraryService library,UserMapper users,EmailTaskService email){this.orders=orders;this.items=items;this.payments=payments;this.games=games;this.library=library;this.users=users;this.email=email;}
    private Order require(String no,Long uid){Order o=orders.byNo(no);if(o==null||(uid!=null&&!uid.equals(o.getUserId())))throw error(ErrorCode.ORDER_NOT_FOUND);return o;}
    private boolean payable(Order o,List<OrderItem> lines){
        if(o.getStatus()!=0||!now().isBefore(o.getExpiresAt()))return false;
        for(OrderItem line:lines){Game g=games.selectById(line.getGameId());if(g==null||g.getStatus()!=GameStatus.ON_SALE.code()||library.owned(o.getUserId(),line.getGameId()))return false;}return true;
    }
    private OrderSummaryVO summary(Order o,List<OrderItem> lines){return new OrderSummaryVO(o.getOrderNo(),OrderStatus.fromCode(o.getStatus()),money(o.getTotalAmount()),lines.size(),toInstant(o.getCreatedAt()),toInstant(o.getExpiresAt()),toInstant(o.getCompletedAt()),toInstant(o.getCancelledAt()),payable(o,lines));}
    private PaymentViewVO payment(Payment p){return p==null?null:new PaymentViewVO(p.getPaymentNo(),PaymentMethod.fromCode(p.getPaymentMethod()),money(p.getAmount()),toInstant(p.getPaidAt()));}
    private CustomerBriefVO customer(long uid){var u=users.selectById(uid);if(u==null)throw error(ErrorCode.SERVICE_UNAVAILABLE);return new CustomerBriefVO(u.getId().toString(),u.getUsername(),u.getNickname());}
    @Override public OrderDetailVO view(Order o){
        var lines=items.lines(o.getId());var s=summary(o,lines);
        var vo=lines.stream().map(l->new OrderLineVO(l.getGameId().toString(),l.getGameName(),money(l.getOriginalPrice()),money(l.getFinalPrice()),money(l.getOriginalPrice().subtract(l.getFinalPrice())))).toList();
        BigDecimal original=lines.stream().map(OrderItem::getOriginalPrice).reduce(BigDecimal.ZERO,BigDecimal::add);
        return new OrderDetailVO(s.orderNo(),s.status(),s.totalAmount(),s.itemCount(),s.createdAt(),s.expiresAt(),s.completedAt(),s.cancelledAt(),s.payable(),vo,money(original),money(original.subtract(o.getTotalAmount())),payment(payments.byOrder(o.getId())));
    }
    @Override @Transactional(readOnly=true) public OrderDetailVO detail(long uid,String no){return view(require(no,uid));}
    private LambdaQueryWrapper<Order> filters(Long uid,OrderStatus status,String no,LocalDateTime start,LocalDateTime end,String sort){
        var q=new LambdaQueryWrapper<Order>();if(uid!=null)q.eq(Order::getUserId,uid);if(status!=null)q.eq(Order::getStatus,status.code());if(no!=null)q.eq(Order::getOrderNo,no);if(start!=null)q.ge(Order::getCreatedAt,start);if(end!=null)q.lt(Order::getCreatedAt,end);
        switch(sort){case "COMPLETED_AT"->q.orderByDesc(Order::getCompletedAt,Order::getId);case "TOTAL_AMOUNT"->q.orderByDesc(Order::getTotalAmount,Order::getId);default->q.orderByDesc(Order::getCreatedAt,Order::getId);}return q;
    }
    @Override @Transactional(readOnly=true) public PageResult<OrderSummaryVO> list(long uid,OrderQueryDTO q){
        var p=orders.selectPage(new Page<Order>(q.page(),q.pageSize()),filters(uid,q.status(),q.orderNo(),q.startAt(),q.endAt(),q.sortBy()));
        return new PageResult<>(p.getRecords().stream().map(o->summary(o,items.lines(o.getId()))).toList(),p.getTotal(),q.page(),q.pageSize(),p.getPages());
    }
    @Override @Transactional(readOnly=true) public PageResult<AdminOrderSummaryVO> adminList(AdminOrderQueryDTO q){
        var p=orders.selectPage(new Page<Order>(q.page(),q.pageSize()),filters(q.userId(),q.status(),q.orderNo(),q.startAt(),q.endAt(),q.sortBy()));
        return new PageResult<>(p.getRecords().stream().map(o->{var s=summary(o,items.lines(o.getId()));return new AdminOrderSummaryVO(s.orderNo(),s.status(),s.totalAmount(),s.itemCount(),s.createdAt(),s.expiresAt(),s.completedAt(),s.cancelledAt(),s.payable(),customer(o.getUserId()));}).toList(),p.getTotal(),q.page(),q.pageSize(),p.getPages());
    }
    @Override @Transactional(readOnly=true) public AdminOrderDetailVO adminDetail(String no){
        Order o=require(no,null);var d=view(o);
        return new AdminOrderDetailVO(d.orderNo(),d.status(),d.totalAmount(),d.itemCount(),d.createdAt(),d.expiresAt(),d.completedAt(),d.cancelledAt(),d.payable(),d.items(),d.originalAmount(),d.discountAmount(),d.payment(),customer(o.getUserId()),email.brief(o.getId()));
    }
    @Override public PaymentResultVO paymentResult(Order o){
        Payment p=payments.byOrder(o.getId());if(p==null||o.getStatus()!=1)throw error(ErrorCode.SERVICE_UNAVAILABLE);
        return new PaymentResultVO(o.getOrderNo(),p.getPaymentNo(),PaymentMethod.fromCode(p.getPaymentMethod()),money(p.getAmount()),OrderStatus.COMPLETED,toInstant(o.getCompletedAt()),items.lines(o.getId()).stream().map(l->l.getGameId().toString()).toList());
    }
}
