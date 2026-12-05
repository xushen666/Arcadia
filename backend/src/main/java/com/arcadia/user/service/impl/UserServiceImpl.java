package com.arcadia.user.service.impl;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.result.PageResult;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.infrastructure.storage.FileStorageService;
import com.arcadia.user.dto.ChangePasswordDTO;
import com.arcadia.user.dto.UpdateProfileDTO;
import com.arcadia.user.dto.UpdateUserStatusDTO;
import com.arcadia.user.dto.UserQueryDTO;
import com.arcadia.user.entity.User;
import com.arcadia.user.enums.UserRole;
import com.arcadia.user.enums.UserStatus;
import com.arcadia.user.mapper.UserMapper;
import com.arcadia.user.security.AuthenticatedUser;
import com.arcadia.user.service.UserService;
import com.arcadia.user.vo.AdminUserVO;
import com.arcadia.user.vo.CustomerBriefVO;
import com.arcadia.user.vo.UserProfileVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.DataAccessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// AI 辅助生成（S4.1）：账户状态校验、个人资料、改密、后台客户管理及管理员初始化实现（API-04～06、09～11）。
@Service
public class UserServiceImpl implements UserService {
    private static final Set<String> ADMIN_USER_SORT_WHITELIST = Set.of("CREATED_AT", "LAST_LOGIN_AT");

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;

    public UserServiceImpl(
        UserMapper userMapper,
        PasswordEncoder passwordEncoder,
        FileStorageService fileStorageService
    ) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.fileStorageService = fileStorageService;
    }

    @Override
    public AuthenticatedUser verifyAuthenticatedUser(long userId, int tokenAuthVersion, String jti, Instant expiresAt) {
        User user;
        try {
            user = userMapper.selectById(userId);
        } catch (DataAccessException ex) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
        if (user == null) {
            throw new BusinessException(ErrorCode.TOKEN_INVALID);
        }
        UserStatus status = UserStatus.fromCode(user.getStatus());
        if (status != UserStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }
        if (user.getAuthVersion() == null || user.getAuthVersion() != tokenAuthVersion) {
            throw new BusinessException(ErrorCode.TOKEN_INVALIDATED);
        }
        return new AuthenticatedUser(
            user.getId(),
            user.getUsername(),
            user.getNickname(),
            UserRole.fromCode(user.getRole()),
            user.getAuthVersion(),
            jti,
            expiresAt
        );
    }

    @Override
    public UserProfileVO getMyProfile(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED);
        }
        return toProfileVO(user);
    }

    @Override
    @Transactional
    public UserProfileVO updateMyProfile(long userId, UpdateProfileDTO dto) {
        if (dto == null || !dto.isNicknamePresent() || dto.getNickname() == null) {
            throw ApiParamSupport.invalidField("nickname", "必须提供非空昵称字段");
        }
        String nickname = UserInputRules.normalizeAndValidateNickname(dto.getNickname(), null);
        User locked = userMapper.selectByIdForUpdate(userId);
        if (locked == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED);
        }
        LocalDateTime nowUtc = ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc());
        locked.setNickname(nickname);
        locked.setUpdatedAt(nowUtc);
        userMapper.updateById(locked);
        return toProfileVO(locked);
    }

    @Override
    @Transactional
    public void changeMyPassword(long userId, ChangePasswordDTO dto) {
        UserInputRules.validateLoginOrOldPassword(dto.oldPassword(), "oldPassword");
        UserInputRules.validateNewPassword(dto.newPassword(), "newPassword");
        if (dto.oldPassword().equals(dto.newPassword())) {
            throw ApiParamSupport.invalidField("newPassword", "新密码不能与当前密码相同");
        }

        // 行锁读取最新账户状态，防止并发改密竞态（S1.3 API-06）
        User locked = userMapper.selectByIdForUpdate(userId);
        if (locked == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED);
        }
        if (!passwordEncoder.matches(dto.oldPassword(), locked.getPasswordHash())) {
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }

        String newHash = passwordEncoder.encode(dto.newPassword());
        LocalDateTime nowUtc = ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc());
        userMapper.incrementPasswordAndAuthVersion(userId, newHash, nowUtc);
    }

    @Override
    public PageResult<AdminUserVO> listAdminUsers(UserQueryDTO query) {
        int page = (query == null || query.page() == null) ? 1 : query.page();
        int pageSize = (query == null || query.pageSize() == null) ? 20 : query.pageSize();
        ApiParamSupport.validatePagination(page, pageSize);

        String keyword = query == null ? null : ApiParamSupport.normalizeOptionalKeyword(query.keyword());
        String escapedKeyword = ApiParamSupport.escapeLike(keyword);
        Instant startAt = query == null ? null : ApiParamSupport.parseOptionalUtcInstant(query.startAt(), "startAt");
        Instant endAt = query == null ? null : ApiParamSupport.parseOptionalUtcInstant(query.endAt(), "endAt");
        ApiParamSupport.validateTimeRange(startAt, endAt);

        String sortBy = (query == null || query.sortBy() == null || query.sortBy().isBlank())
            ? "CREATED_AT"
            : query.sortBy().trim();
        if (!ADMIN_USER_SORT_WHITELIST.contains(sortBy)) {
            throw ApiParamSupport.invalidField("sortBy", "排序字段仅支持 CREATED_AT 或 LAST_LOGIN_AT");
        }

        Integer statusCode = (query == null || query.status() == null) ? null : query.status().code();
        IPage<User> resultPage = userMapper.selectAdminPlayersPage(
            new Page<>(page, pageSize),
            escapedKeyword,
            statusCode,
            ApiParamSupport.toUtcDateTime(startAt),
            ApiParamSupport.toUtcDateTime(endAt),
            sortBy
        );

        List<AdminUserVO> items = resultPage.getRecords().stream()
            .map(this::toAdminUserVO)
            .toList();
        long total = resultPage.getTotal();
        long totalPages = total == 0 ? 0 : resultPage.getPages();
        return new PageResult<>(items, total, page, pageSize, totalPages);
    }

    @Override
    public AdminUserVO getAdminUser(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null || UserRole.fromCode(user.getRole()) != UserRole.PLAYER) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return toAdminUserVO(user);
    }

    @Override
    @Transactional
    public AdminUserVO updateAdminUserStatus(long userId, UpdateUserStatusDTO dto) {
        User locked = userMapper.selectByIdForUpdate(userId);
        if (locked == null || UserRole.fromCode(locked.getRole()) != UserRole.PLAYER) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        UserStatus current = UserStatus.fromCode(locked.getStatus());
        UserStatus target = dto.status();
        if (current == target) {
            return toAdminUserVO(locked);
        }
        LocalDateTime nowUtc = ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc());
        userMapper.incrementStatusAndAuthVersion(userId, target.code(), nowUtc);
        locked.setStatus(target.code());
        locked.setAuthVersion(locked.getAuthVersion() + 1);
        locked.setUpdatedAt(nowUtc);
        return toAdminUserVO(locked);
    }

    @Override
    public CustomerBriefVO getCustomerBrief(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        return new CustomerBriefVO(user.getId(), user.getUsername(), user.getNickname());
    }

    @Override
    public Map<Long, CustomerBriefVO> getCustomerBriefMap(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        List<User> users = userMapper.selectByIds(userIds);
        Map<Long, CustomerBriefVO> map = new HashMap<>(users.size());
        for (User user : users) {
            map.put(user.getId(), new CustomerBriefVO(user.getId(), user.getUsername(), user.getNickname()));
        }
        return map;
    }

    @Override
    public String getUserEmail(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return user.getEmail();
    }

    @Override
    @Transactional
    public boolean bootstrapAdminIfAbsent(String rawUsername, String rawEmail, String rawPassword, String rawNickname) {
        String username = UserInputRules.normalizeAndValidateUsername(rawUsername);
        String email = UserInputRules.normalizeAndValidateEmail(rawEmail);
        UserInputRules.validateNewPassword(rawPassword, "password");
        String nickname = (rawNickname == null || rawNickname.isBlank())
            ? username
            : UserInputRules.normalizeAndValidateNickname(rawNickname, username);

        long existingAdmins = userMapper.selectCount(
            new LambdaQueryWrapper<User>().eq(User::getRole, UserRole.ADMIN.code())
        );
        if (existingAdmins > 0) {
            return false;
        }
        long duplicate = userMapper.selectCount(
            new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)
                .or()
                .eq(User::getEmail, email)
        );
        if (duplicate > 0) {
            return false;
        }

        LocalDateTime nowUtc = ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc());
        User admin = new User();
        admin.setUsername(username);
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(rawPassword));
        admin.setNickname(nickname);
        admin.setRole(UserRole.ADMIN.code());
        admin.setStatus(UserStatus.ACTIVE.code());
        admin.setAuthVersion(1);
        admin.setCreatedAt(nowUtc);
        admin.setUpdatedAt(nowUtc);
        userMapper.insert(admin);
        return true;
    }

    private UserProfileVO toProfileVO(User user) {
        return new UserProfileVO(
            user.getId(),
            user.getUsername(),
            user.getNickname(),
            UserRole.fromCode(user.getRole()),
            fileStorageService.resolveUrl(user.getAvatarKey()),
            user.getEmail(),
            ApiParamSupport.toInstant(user.getCreatedAt()),
            ApiParamSupport.toInstant(user.getLastLoginAt())
        );
    }

    private AdminUserVO toAdminUserVO(User user) {
        return new AdminUserVO(
            user.getId(),
            user.getUsername(),
            user.getNickname(),
            UserRole.fromCode(user.getRole()),
            fileStorageService.resolveUrl(user.getAvatarKey()),
            user.getEmail(),
            ApiParamSupport.toInstant(user.getCreatedAt()),
            ApiParamSupport.toInstant(user.getLastLoginAt()),
            UserStatus.fromCode(user.getStatus()),
            ApiParamSupport.toInstant(user.getUpdatedAt())
        );
    }
}
