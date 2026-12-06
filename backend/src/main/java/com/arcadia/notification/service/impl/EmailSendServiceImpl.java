package com.arcadia.notification.service.impl;
// AI 辅助生成（S4.5）：按 S1.5 A01 有限邮件周期及租约协议。
import com.arcadia.notification.entity.EmailTask;
import com.arcadia.notification.service.EmailSendService;
import com.arcadia.notification.vo.EmailContentVO;
import com.arcadia.infrastructure.redis.RedisKey;
import jakarta.annotation.PostConstruct;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import org.slf4j.LoggerFactory;
@Service public class EmailSendServiceImpl implements EmailSendService {
    private static final DefaultRedisScript<Long> BUDGET=new DefaultRedisScript<>("""
        local wait=0
        for i=1,2 do
          local raw=redis.call('GET',KEYS[i])
          if raw then
            local n=tonumber(raw)
            local ttl=redis.call('PTTL',KEYS[i])
            if not n or ttl<0 then return tonumber(ARGV[3]) end
            if n>=tonumber(ARGV[i]) then wait=math.max(wait,ttl,1) end
          end
        end
        if wait>0 then return wait end
        for i=1,2 do
          local n=redis.call('INCR',KEYS[i])
          if n==1 then redis.call('PEXPIRE',KEYS[i],ARGV[3]) end
        end
        return 0
        """,Long.class);
    private final ObjectProvider<JavaMailSender> sender;private final StringRedisTemplate redis;private final JsonMapper json;
    private final String from;private final boolean enabled;private final int global,recipient;
    public EmailSendServiceImpl(ObjectProvider<JavaMailSender> sender,StringRedisTemplate redis,JsonMapper json,
        @Value("${arcadia.notification.enabled:false}") boolean enabled,@Value("${arcadia.notification.from:}") String from,
        @Value("${arcadia.notification.global-per-window:20}") int global,@Value("${arcadia.notification.recipient-per-window:2}") int recipient){
        this.sender=sender;this.redis=redis;this.json=json;this.enabled=enabled;this.from=from;this.global=Math.max(1,global);this.recipient=Math.max(1,recipient);
    }
    // AI 辅助修订（S5.2）：校验实际 MailSender 配置，配置有误时保留任务和购买能力。
    @PostConstruct
    void reportInvalidConfiguration() {
        if (enabled && !ready()) {
            LoggerFactory.getLogger(getClass()).warn("Email dispatch disabled reason=MAIL_CONFIGURATION_ERROR");
        }
    }

    @Override
    public boolean ready() {
        if (!enabled || !(sender.getIfAvailable() instanceof JavaMailSenderImpl smtp)
            || !hasText(smtp.getHost()) || smtp.getPort() < 1 || smtp.getPort() > 65535
            || !hasText(smtp.getUsername()) || !hasText(smtp.getPassword()) || !validFrom()) {
            return false;
        }
        Properties properties = smtp.getJavaMailProperties();
        boolean implicitTls = enabled(properties, "mail.smtp.ssl.enable");
        boolean startTls = enabled(properties, "mail.smtp.starttls.enable");
        return "smtp".equals(smtp.getProtocol())
            && implicitTls != startTls
            && (implicitTls || enabled(properties, "mail.smtp.starttls.required"))
            && enabled(properties, "mail.smtp.auth")
            && enabled(properties, "mail.smtp.ssl.checkserveridentity")
            && !hasText(properties.getProperty("mail.smtp.ssl.trust"))
            && (!"smtp.qq.com".equalsIgnoreCase(smtp.getHost()) || from.equalsIgnoreCase(smtp.getUsername()));
    }

    private boolean validFrom() {
        try {
            var address = new InternetAddress(from, true);
            return from.contains("@") && from.equals(address.getAddress()) && !address.isGroup();
        } catch (AddressException ex) {
            return false;
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean enabled(Properties properties, String name) {
        return Boolean.parseBoolean(properties.getProperty(name));
    }
    private String digest(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException("Digest unavailable");}}
    @Override public long reserveBudget(String address){
        try{
            Long delay=redis.execute(BUDGET,List.of(RedisKey.emailSendGlobal(),RedisKey.emailSendRecipient(digest(address))),String.valueOf(global),String.valueOf(recipient),"900000");
            return delay==null?60:Math.max(0,(delay+999)/1000);
        }catch(RuntimeException e){LoggerFactory.getLogger(getClass()).warn("Email budget unavailable type={}",e.getClass().getSimpleName());return 60;}
    }
    @Override public Outcome send(EmailTask task){
        if(!ready())return new Outcome(false,true,"MAIL_CONFIGURATION_ERROR");
        EmailContentVO c;
        try{c=json.readValue(task.getPayload(),EmailContentVO.class);if(c.orderNo()==null||c.gameNames()==null||c.totalAmount()==null||c.purchasedAt()==null)return new Outcome(false,true,"INVALID_CONTENT");}
        catch(RuntimeException e){return new Outcome(false,true,"INVALID_CONTENT");}
        if(task.getLeaseUntil()==null||!Instant.now().isBefore(task.getLeaseUntil().toInstant(ZoneOffset.UTC)))return new Outcome(false,false,"LEASE_EXPIRED");
        try{
            SimpleMailMessage message=new SimpleMailMessage();
            message.setFrom(from);message.setTo(task.getRecipient());message.setSubject("Arcadia 购买确认");
            message.setText("Arcadia 模拟商城购买确认\n订单号："+c.orderNo()+"\n游戏："+String.join("、",c.gameNames())+"\n模拟成交金额：CNY "+c.totalAmount()+"\n完成时间（UTC）："+c.purchasedAt()+"\n请前往 Arcadia 游戏库查看已获得的游戏权益。\n此邮件仅确认模拟购买，不作为真实支付凭证。");
            sender.getObject().send(message);return new Outcome(true,false,null);
        }catch(MailAuthenticationException|MailParseException e){return new Outcome(false,true,"SMTP_PERMANENT_FAILURE");}
        catch (MailSendException ex) {
            if (hasInvalidRecipient(ex) || Arrays.stream(ex.getMessageExceptions()).anyMatch(this::hasInvalidRecipient)) {
                return new Outcome(false, true, "SMTP_PERMANENT_FAILURE");
            }
            return new Outcome(false, false, "SMTP_TEMPORARY_FAILURE");
        }
        catch(MailException e){return new Outcome(false,false,"SMTP_TEMPORARY_FAILURE");}
    }

    private boolean hasInvalidRecipient(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SendFailedException rejected && rejected.getInvalidAddresses() != null
                && rejected.getInvalidAddresses().length > 0) {
                return true;
            }
        }
        return false;
    }
}
