package com.arcadia.user.service;

import com.arcadia.common.result.PageResult;
import com.arcadia.user.dto.ChangePasswordDTO;
import com.arcadia.user.dto.UpdateProfileDTO;
import com.arcadia.user.dto.UpdateUserStatusDTO;
import com.arcadia.user.dto.UserQueryDTO;
import com.arcadia.user.security.AuthenticatedUser;
import com.arcadia.user.vo.AdminUserVO;
import com.arcadia.user.vo.CustomerBriefVO;
import com.arcadia.user.vo.UserProfileVO;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;

// AI 辅助生成（S4.1）：账户、资料、密码、客户管理及跨模块最小摘要查询接口（S1.4 §3.2.1 / §5.1）。
public interface UserService {
    AuthenticatedUser verifyAuthenticatedUser(long userId, int tokenAuthVersion, String jti, Instant expiresAt);

    UserProfileVO getMyProfile(long userId);

    UserProfileVO updateMyProfile(long userId, UpdateProfileDTO dto);

    void changeMyPassword(long userId, ChangePasswordDTO dto);

    PageResult<AdminUserVO> listAdminUsers(UserQueryDTO query);

    AdminUserVO getAdminUser(long userId);

    AdminUserVO updateAdminUserStatus(long userId, UpdateUserStatusDTO dto);

    CustomerBriefVO getCustomerBrief(long userId);

    Map<Long, CustomerBriefVO> getCustomerBriefMap(Collection<Long> userIds);

    String getUserEmail(long userId);

    boolean bootstrapAdminIfAbsent(String username, String email, String rawPassword, String nickname);
}
