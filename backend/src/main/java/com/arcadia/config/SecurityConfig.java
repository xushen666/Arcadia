package com.arcadia.config;

import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.result.Result;
import com.arcadia.user.security.JwtAuthenticationFilter;
import com.arcadia.user.security.JwtTokenProvider;
import com.arcadia.user.security.SecurityErrorHandler;
import com.arcadia.user.security.TokenRevocationStore;
import com.arcadia.user.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.json.JsonMapper;

// AI 辅助生成（S3/S4.1）：无会话单 JWT 安全链，严格划分 PUBLIC、AUTH、PLAYER 与 ADMIN 边界。
@Configuration
public class SecurityConfig {
    private static final String[] DEV_PATHS = {
        "/api/v1/_dev/health", "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml",
        "/swagger-ui.html", "/swagger-ui/**"
    };

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        JsonMapper mapper,
        Environment environment,
        ObjectProvider<JwtTokenProvider> tokenProvider,
        ObjectProvider<TokenRevocationStore> revocationStore,
        ObjectProvider<UserService> userService,
        ObjectProvider<SecurityErrorHandler> securityErrorHandler
    ) throws Exception {
        boolean dev = environment.acceptsProfiles(Profiles.of("dev & !prod"));
        SecurityErrorHandler errorHandler = securityErrorHandler.getIfAvailable(() -> new SecurityErrorHandler(mapper));

        http
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> {
                if (dev) {
                    auth.requestMatchers(HttpMethod.GET, DEV_PATHS).permitAll();
                } else {
                    // AI 辅助修订（S5.5）：Swagger 的 WebJar 资源独立于 springdoc 控制器开关。
                    auth.requestMatchers(DEV_PATHS).denyAll();
                    auth.requestMatchers("/webjars/swagger-ui/**").denyAll();
                }
                // PUBLIC 接口（6 个）
                auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll();
                auth.requestMatchers(HttpMethod.GET, "/api/v1/store/home", "/api/v1/games",
                    "/api/v1/games/*", "/api/v1/taxonomy").permitAll();

                // AUTH 接口（6 个：PLAYER 与 ADMIN 均可访问）
                auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/logout").authenticated();
                auth.requestMatchers("/api/v1/me/profile", "/api/v1/me/password", "/api/v1/me/avatar").authenticated();

                // PLAYER 专属接口（16 个）
                auth.requestMatchers("/api/v1/me/**").hasRole("PLAYER");

                // ADMIN 专属接口（30 个）
                auth.requestMatchers("/api/v1/admin/**").hasRole("ADMIN");

                // 其余未匹配路径默认要求认证并失败关闭
                auth.anyRequest().authenticated();
            })
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((req, res, ex) -> write(res, mapper, ErrorCode.UNAUTHENTICATED))
                .accessDeniedHandler((req, res, ex) -> write(res, mapper, ErrorCode.ACCESS_DENIED)));

        JwtTokenProvider jwt = tokenProvider.getIfAvailable();
        TokenRevocationStore revocations = revocationStore.getIfAvailable();
        UserService users = userService.getIfAvailable();
        if (jwt != null && revocations != null && users != null) {
            http.addFilterBefore(
                new JwtAuthenticationFilter(jwt, revocations, users, errorHandler),
                UsernamePasswordAuthenticationFilter.class
            );
        }
        return http.build();
    }

    private void write(HttpServletResponse response, JsonMapper mapper, ErrorCode code)
            throws IOException {
        response.setStatus(code.status().value());
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), Result.failure(code.name(), code.message(), null));
    }
}
