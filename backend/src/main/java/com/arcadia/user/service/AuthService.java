package com.arcadia.user.service;

import com.arcadia.user.dto.LoginDTO;
import com.arcadia.user.dto.RegisterDTO;
import com.arcadia.user.security.AuthenticatedUser;
import com.arcadia.user.vo.LoginResultVO;
import com.arcadia.user.vo.UserProfileVO;

// AI 辅助生成（S4.1）：认证业务服务接口（S1.4 §3.2.1：注册、登录、注销）。
public interface AuthService {
    UserProfileVO register(RegisterDTO dto, String clientIp);

    LoginResultVO login(LoginDTO dto, String clientIp);

    void logout(AuthenticatedUser currentUser);
}
