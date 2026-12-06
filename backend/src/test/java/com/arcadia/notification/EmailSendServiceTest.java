package com.arcadia.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.arcadia.notification.entity.EmailTask;
import com.arcadia.notification.service.EmailSendService.Outcome;
import com.arcadia.notification.service.impl.EmailSendServiceImpl;
import com.arcadia.notification.vo.EmailContentVO;
import jakarta.mail.Address;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.InternetAddress;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import tools.jackson.databind.json.JsonMapper;

// AI 辅助生成（S5.2）：模拟 SMTP 应答、故障及 Redis 中断，避免实际认证失败和重复发送。
class EmailSendServiceTest {
    private static final String ADDRESS = "controlled@example.invalid";
    private final JavaMailSenderImpl mail = spy(new JavaMailSenderImpl());
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final JsonMapper json = JsonMapper.builder().findAndAddModules().build();

    @BeforeEach
    void configureSender() {
        mail.setHost("smtp.qq.com");
        mail.setPort(465);
        mail.setProtocol("smtp");
        mail.setUsername(ADDRESS);
        mail.setPassword("placeholder");
        property("mail.smtp.ssl.enable", true);
        property("mail.smtp.auth", true);
        property("mail.smtp.ssl.checkserveridentity", true);
    }

    @Test
    void acceptsExactlyOneVerifiedTlsMode() {
        var service = service(true, ADDRESS);
        assertTrue(service.ready());
        property("mail.smtp.starttls.enable", true);
        assertFalse(service.ready(), "TLS 模式冲突");
        property("mail.smtp.ssl.enable", false);
        assertFalse(service.ready(), "禁止可降级的 STARTTLS");
        property("mail.smtp.starttls.required", true);
        assertTrue(service.ready());
        property("mail.smtp.starttls.enable", false);
        assertFalse(service.ready(), "禁止明文认证");
        property("mail.smtp.ssl.enable", true);
        property("mail.smtp.ssl.checkserveridentity", false);
        assertFalse(service.ready(), "须校验服务端身份");
    }

    @Test
    void invalidConfigurationNeverSends() {
        assertFalse(service(false, ADDRESS).ready());
        assertFalse(service(true, "name <controlled@example.invalid>").ready());
        assertFalse(service(true, "other@example.invalid").ready());
        mail.getJavaMailProperties().setProperty("mail.smtp.ssl.trust", "*");
        assertFalse(service(true, ADDRESS).ready());
        mail.getJavaMailProperties().remove("mail.smtp.ssl.trust");
        mail.setPassword("");
        assertEquals(new Outcome(false, true, "MAIL_CONFIGURATION_ERROR"), service(true, ADDRESS).send(task()));
        verify(mail, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendsPurchaseSnapshotWithSimulationNotice() {
        doNothing().when(mail).send(any(SimpleMailMessage.class));
        assertEquals(new Outcome(true, false, null), service(true, ADDRESS).send(task()));
        var sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(sent.capture());
        var message = sent.getValue();
        assertEquals(ADDRESS, message.getFrom());
        assertArrayEquals(new String[] {ADDRESS}, message.getTo());
        assertEquals("Arcadia 购买确认", message.getSubject());
        for (String part : List.of("ARC-TEST", "验收游戏", "29.90", "2026-12-06T00:00:00Z", "游戏库", "不作为真实支付凭证")) {
            assertTrue(message.getText().contains(part));
        }
    }

    @Test
    void classifiesRepliesWithoutExposingRawMessages() throws Exception {
        var service = service(true, ADDRESS);
        var address = new InternetAddress(ADDRESS);
        var transientReply = new SendFailedException("private reply", null, null, new Address[] {address}, null);
        var permanentReply = new SendFailedException("private reply", null, null, null, new Address[] {address});
        doThrow(new MailAuthenticationException("private reply"),
            new MailSendException("private reply", new SocketTimeoutException()),
            new MailSendException("private reply", null, Map.of("test-message", transientReply)),
            new MailSendException("private reply", null, Map.of("test-message", permanentReply)))
            .when(mail).send(any(SimpleMailMessage.class));
        var permanent = new Outcome(false, true, "SMTP_PERMANENT_FAILURE");
        var temporary = new Outcome(false, false, "SMTP_TEMPORARY_FAILURE");
        assertEquals(permanent, service.send(task()));
        assertEquals(temporary, service.send(task()));
        assertEquals(temporary, service.send(task()));
        assertEquals(permanent, service.send(task()));
    }

    @Test
    void unavailableRedisDefersSending() {
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class)))
            .thenThrow(new RedisConnectionFailureException("test"));
        assertEquals(60, service(true, ADDRESS).reserveBudget(ADDRESS));
        verify(mail, never()).send(any(SimpleMailMessage.class));
    }

    private EmailSendServiceImpl service(boolean enabled, String from) {
        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mail);
        when(provider.getObject()).thenReturn(mail);
        return new EmailSendServiceImpl(provider, redis, json, enabled, from, 20, 2);
    }

    private void property(String key, boolean enabled) {
        mail.getJavaMailProperties().setProperty(key, Boolean.toString(enabled));
    }

    private EmailTask task() {
        var task = new EmailTask();
        task.setRecipient(ADDRESS);
        task.setLeaseUntil(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(1));
        task.setPayload(json.writeValueAsString(
            new EmailContentVO("ARC-TEST", List.of("验收游戏"), "29.90", Instant.parse("2026-12-06T00:00:00Z"))));
        return task;
    }
}
