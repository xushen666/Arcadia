package com.arcadia.config;

import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.result.Result;
import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

// AI 辅助生成（S3）：暂不签发 JWT；仅 dev 探针开放，其余请求拒绝。
@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JsonMapper mapper,
                                            Environment environment) throws Exception {
        boolean dev = environment.acceptsProfiles(Profiles.of("dev & !prod"));
        return http
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> {
                if (dev) {
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/_dev/health", "/v3/api-docs",
                        "/v3/api-docs/**", "/v3/api-docs.yaml", "/swagger-ui.html", "/swagger-ui/**").permitAll();
                }
                auth.anyRequest().denyAll();
            })
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((req, res, ex) -> write(res, mapper, ErrorCode.UNAUTHENTICATED))
                .accessDeniedHandler((req, res, ex) -> write(res, mapper, ErrorCode.ACCESS_DENIED)))
            .build();
    }

    private void write(HttpServletResponse response, JsonMapper mapper, ErrorCode code)
            throws IOException {
        response.setStatus(code.status().value());
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), Result.failure(code.name(), code.message(), null));
    }
}
