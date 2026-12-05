package com.arcadia.user.security;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.user.service.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

// AI 辅助生成（S4.1）：单 JWT 认证过滤器（S1.3 §2.5、S1.4 §3.2.1），由 SecurityConfig 注册到安全链中，避免作为普通 Servlet Filter 重复执行。
// 区分跳过旧凭证入口（注册/登录）、可选认证公开查询（依赖故障匿名降级）与受保护接口（依赖故障返回 503）。
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;
    private final TokenRevocationStore revocationStore;
    private final UserService userService;
    private final SecurityErrorHandler errorHandler;

    public JwtAuthenticationFilter(
        JwtTokenProvider tokenProvider,
        TokenRevocationStore revocationStore,
        UserService userService,
        SecurityErrorHandler errorHandler
    ) {
        this.tokenProvider = tokenProvider;
        this.revocationStore = revocationStore;
        this.userService = userService;
        this.errorHandler = errorHandler;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String method = request.getMethod();
        String uri = request.getRequestURI();

        // 注册、登录及开发探针不读取旧凭证（S1.3 §2.5）
        if (isAuthBypassEndpoint(method, uri)) {
            filterChain.doFilter(request, response);
            return;
        }

        boolean optionalAuth = isOptionalAuthStoreEndpoint(method, uri);
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || authHeader.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        if (!authHeader.startsWith(BEARER_PREFIX) || authHeader.length() <= BEARER_PREFIX.length()) {
            errorHandler.writeError(response, ErrorCode.TOKEN_INVALID);
            return;
        }

        String rawToken = authHeader.substring(BEARER_PREFIX.length()).trim();
        if (rawToken.isEmpty()) {
            errorHandler.writeError(response, ErrorCode.TOKEN_INVALID);
            return;
        }

        try {
            JwtTokenProvider.VerifiedClaims claims = tokenProvider.parseAndValidate(rawToken);
            revocationStore.assertNotRevoked(claims.jti());
            AuthenticatedUser principal = userService.verifyAuthenticatedUser(
                claims.userId(),
                claims.authVersion(),
                claims.jti(),
                claims.expiresAt()
            );
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + principal.role().name()))
            );
            SecurityContextHolder.getContext().setAuthentication(authentication);
            filterChain.doFilter(request, response);
        } catch (BusinessException ex) {
            SecurityContextHolder.clearContext();
            if (optionalAuth && isDependencyUnavailable(ex.errorCode())) {
                log.warn("Optional-auth store endpoint degraded to anonymous uri={} code={}", uri, ex.errorCode().name());
                filterChain.doFilter(request, response);
                return;
            }
            errorHandler.writeError(response, ex.errorCode());
        }
    }

    private boolean isAuthBypassEndpoint(String method, String uri) {
        if (HttpMethod.POST.matches(method)
            && ("/api/v1/auth/register".equals(uri) || "/api/v1/auth/login".equals(uri))) {
            return true;
        }
        if (HttpMethod.GET.matches(method)
            && ("/api/v1/_dev/health".equals(uri)
                || uri.startsWith("/v3/api-docs")
                || uri.startsWith("/swagger-ui"))) {
            return true;
        }
        return false;
    }

    private boolean isOptionalAuthStoreEndpoint(String method, String uri) {
        if (!HttpMethod.GET.matches(method)) {
            return false;
        }
        return "/api/v1/store/home".equals(uri)
            || "/api/v1/games".equals(uri)
            || "/api/v1/taxonomy".equals(uri)
            || uri.matches("^/api/v1/games/[^/]+$");
    }

    private boolean isDependencyUnavailable(ErrorCode code) {
        return code == ErrorCode.AUTH_SERVICE_UNAVAILABLE || code == ErrorCode.SERVICE_UNAVAILABLE;
    }
}
