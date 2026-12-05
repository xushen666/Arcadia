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
import com.arcadia.user.mapper.UserMapper;
import com.arcadia.operation.service.ActivityLogService;
import com.arcadia.notification.service.EmailTaskService;
import com.arcadia.notification.vo.EmailContentVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.TransactionException;
@Service public class PaymentServiceImpl implements PaymentService{
    private final OrderMapper orders;private final OrderItemMapper items;private final PaymentMapper payments;private final GamePriceService prices;private final CheckoutService checkout;private final OrderQueryService query;private final LibraryService library;private final WishlistService wishlist;private final CartService cart;private final ActivityLogService logs;private final EmailTaskService email;private final UserMapper users;private final GameQueryService catalog;private final TransactionTemplate tx;private final boolean mockFailure;
    public PaymentServiceImpl(OrderMapper orders,OrderItemMapper items,PaymentMapper payments,GamePriceService prices,CheckoutService checkout,OrderQueryService query,LibraryService library,WishlistService wishlist,CartService cart,ActivityLogService logs,EmailTaskService email,UserMapper users,GameQueryService catalog,TransactionTemplate tx,Environment env,@Value("${arcadia.trade.test-payment-failure:false}") boolean fail){
        this.orders=orders;this.items=items;this.payments=payments;this.prices=prices;this.checkout=checkout;this.query=query;this.library=library;this.wishlist=wishlist;this.cart=cart;this.logs=logs;this.email=email;this.users=users;this.catalog=catalog;this.tx=tx;this.mockFailure=fail&&env.matchesProfiles("test & !prod");
    }
    private void cancelExpired(Order o){o.setStatus(2);o.setCancelledAt(now());orders.updateById(o);}
    @Override public PaymentResultVO pay(long uid,String no){
        try{
            PaymentResultVO result=tx.execute(s->{
                Order o=orders.lock(no);if(o==null||o.getUserId()!=uid)throw error(ErrorCode.ORDER_NOT_FOUND);
                if(o.getStatus()==1)return query.paymentResult(o);
                if(o.getStatus()!=0)throw error(ErrorCode.ORDER_STATE_CONFLICT);
                if(!now().isBefore(o.getExpiresAt())){cancelExpired(o);return null;}
                var lines=items.lines(o.getId());if(lines.isEmpty())throw error(ErrorCode.SERVICE_UNAVAILABLE);
                List<Long> ids=lines.stream().map(OrderItem::getGameId).sorted().toList();List<Game> games=new ArrayList<>();
                for(long id:ids)games.add(prices.lockGameOrNull(id));
                LocalDateTime at=now();if(!at.isBefore(o.getExpiresAt())){cancelExpired(o);return null;}
                checkout.checkLocked(uid,games,ids);
                if(o.getTotalAmount().signum()!=0&&mockFailure)throw error(ErrorCode.PAYMENT_FAILED);
                var user=users.selectById(uid);if(user==null)throw error(ErrorCode.SERVICE_UNAVAILABLE);
                Payment p=new Payment();p.setOrderId(o.getId());p.setPaymentNo("PAY"+UUID.randomUUID().toString().replace("-",""));p.setAmount(o.getTotalAmount());p.setPaymentMethod(o.getTotalAmount().signum()==0?1:0);p.setPaidAt(at);payments.insert(p);
                for(var line:lines){library.grant(uid,line.getGameId(),line.getId(),at);logs.recordPurchase(uid,line.getGameId(),line.getId(),at);}
                cart.removePurchased(uid,ids);wishlist.removePurchased(uid,ids);
                o.setStatus(1);o.setCompletedAt(at);orders.updateById(o);
                email.enqueue(o.getId(),user.getEmail(),new EmailContentVO(o.getOrderNo(),lines.stream().map(OrderItem::getGameName).toList(),money(o.getTotalAmount()),toInstant(at)));
                for(long id:ids)catalog.invalidate(id);
                return new PaymentResultVO(o.getOrderNo(),p.getPaymentNo(),PaymentMethod.fromCode(p.getPaymentMethod()),money(p.getAmount()),OrderStatus.COMPLETED,toInstant(at),ids.stream().map(String::valueOf).toList());
            });
            // 超时取消已提交后才抛业务异常。
            if(result==null)throw error(ErrorCode.ORDER_EXPIRED);return result;
        }catch(DataAccessException|TransactionException e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Payment transaction failed order={} type={}",no,e.getClass().getSimpleName());throw error(ErrorCode.SERVICE_UNAVAILABLE);}
    }
}
