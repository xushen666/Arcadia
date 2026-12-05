package com.arcadia.user.controller;

import com.arcadia.common.result.Result;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.common.web.ClientIpResolver;
import com.arcadia.user.dto.LoginDTO;
import com.arcadia.user.dto.RegisterDTO;
import com.arcadia.user.security.AuthenticatedUser;
import com.arcadia.user.service.AuthService;
import com.arcadia.user.vo.LoginResultVO;
import com.arcadia.user.vo.UserProfileVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// AI 辅助生成（S4.1）：认证控制器（API-01 注册、API-02 登录、API-03 注销）。
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;
    private final ClientIpResolver clientIpResolver;

    public AuthController(AuthService authService, ClientIpResolver clientIpResolver) {
        this.authService = authService;
        this.clientIpResolver = clientIpResolver;
    }

    @PostMapping("/register")
    public ResponseEntity<Result<UserProfileVO>> register(
        @Valid @RequestBody RegisterDTO dto,
        HttpServletRequest request
    ) {
        UserProfileVO profile = authService.register(dto, clientIpResolver.resolve(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(Result.success(profile));
    }

    @PostMapping("/login")
    public Result<LoginResultVO> login(
        @Valid @RequestBody LoginDTO dto,
        HttpServletRequest request
    ) {
        return Result.success(authService.login(dto, clientIpResolver.resolve(request)));
    }

    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        ApiParamSupport.assertNoRequestBody(request);
        authService.logout(AuthenticatedUser.requireCurrent());
        return Result.success(null);
    }
}
