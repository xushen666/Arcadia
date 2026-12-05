package com.arcadia.user.security;

import com.arcadia.user.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

// AI 辅助生成（S4.1）：遵循 S3 §4 一次性本地管理员安全初始化入口，默认关闭，不把明文密码写入日志或种子文件。
@Component
public class AdminBootstrapRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final boolean enabled;
    private final String username;
    private final String email;
    private final String password;
    private final String nickname;
    private final UserService userService;

    public AdminBootstrapRunner(
        @Value("${arcadia.bootstrap.admin.enabled:false}") boolean enabled,
        @Value("${arcadia.bootstrap.admin.username:}") String username,
        @Value("${arcadia.bootstrap.admin.email:}") String email,
        @Value("${arcadia.bootstrap.admin.password:}") String password,
        @Value("${arcadia.bootstrap.admin.nickname:}") String nickname,
        UserService userService
    ) {
        this.enabled = enabled;
        this.username = username;
        this.email = email;
        this.password = password;
        this.nickname = nickname;
        this.userService = userService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        boolean created = userService.bootstrapAdminIfAbsent(username, email, password, nickname);
        if (created) {
            log.info("[ADMIN-BOOTSTRAP] Initial administrator account '{}' created successfully", username.trim().toLowerCase());
        } else {
            log.info("[ADMIN-BOOTSTRAP] Administrator already exists or identifier in use; skipped initialization");
        }
    }
}
