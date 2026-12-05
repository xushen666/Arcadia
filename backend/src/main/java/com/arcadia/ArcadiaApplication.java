package com.arcadia;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// AI 辅助生成（S3）：认证模块尚未实现，不启用框架生成的默认用户。
@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class ArcadiaApplication {
    public static void main(String[] args) {
        SpringApplication.run(ArcadiaApplication.class, args);
    }
}
