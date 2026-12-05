package com.arcadia.user.service.impl;

import com.arcadia.common.exception.BusinessException;
import com.arcadia.common.exception.ErrorCode;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.infrastructure.redis.RateLimiter;
import com.arcadia.infrastructure.redis.RedisKey;
import com.arcadia.infrastructure.storage.FileStorageService;
import com.arcadia.user.dto.LoginDTO;
import com.arcadia.user.dto.RegisterDTO;
import com.arcadia.user.entity.User;
import com.arcadia.user.enums.IdentifierType;
import com.arcadia.user.enums.UserRole;
import com.arcadia.user.enums.UserStatus;
import com.arcadia.user.mapper.UserMapper;
import com.arcadia.user.security.AuthenticatedUser;
import com.arcadia.user.security.JwtTokenProvider;
import com.arcadia.user.security.TokenRevocationStore;
import com.arcadia.user.service.AuthService;
import com.arcadia.user.vo.LoginResultVO;
import com.arcadia.user.vo.UserBriefVO;
import com.arcadia.user.vo.UserProfileVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

// AI 辅助生成（S4.1）：认证服务实现（API-01～03），保证限流、密码校验与认证版本读取一致。
@Service
public class AuthServiceImpl implements AuthService {
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenRevocationStore revocationStore;
    private final RateLimiter rateLimiter;
    private final FileStorageService fileStorageService;
    private final TransactionTemplate transactionTemplate;

    private final long registerMaxAttempts;
    private final Duration registerWindow;
    private final long loginAccountMaxFailures;
    private final long loginIpMaxAttempts;
    private final Duration loginWindow;
    private final String dummyPasswordHash;

    public AuthServiceImpl(
        UserMapper userMapper,
        PasswordEncoder passwordEncoder,
        JwtTokenProvider jwtTokenProvider,
        TokenRevocationStore revocationStore,
        RateLimiter rateLimiter,
        FileStorageService fileStorageService,
        TransactionTemplate transactionTemplate,
        @Value("${arcadia.security.rate-limit.register-max-attempts:10}") long registerMaxAttempts,
        @Value("${arcadia.security.rate-limit.register-window-seconds:900}") long registerWindowSeconds,
        @Value("${arcadia.security.rate-limit.login-account-max-failures:5}") long loginAccountMaxFailures,
        @Value("${arcadia.security.rate-limit.login-ip-max-attempts:30}") long loginIpMaxAttempts,
        @Value("${arcadia.security.rate-limit.login-window-seconds:900}") long loginWindowSeconds
    ) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.revocationStore = revocationStore;
        this.rateLimiter = rateLimiter;
        this.fileStorageService = fileStorageService;
        this.transactionTemplate = transactionTemplate;
        this.registerMaxAttempts = registerMaxAttempts;
        this.registerWindow = Duration.ofSeconds(registerWindowSeconds);
        this.loginAccountMaxFailures = loginAccountMaxFailures;
        this.loginIpMaxAttempts = loginIpMaxAttempts;
        this.loginWindow = Duration.ofSeconds(loginWindowSeconds);
        this.dummyPasswordHash = passwordEncoder.encode("arcadia-dummy-timing-guard-password");
    }

    @Override
    public UserProfileVO register(RegisterDTO dto, String clientIp) {
        String username = UserInputRules.normalizeAndValidateUsername(dto.username());
        String email = UserInputRules.normalizeAndValidateEmail(dto.email());
        UserInputRules.validateNewPassword(dto.password(), "password");
        String nickname = UserInputRules.normalizeAndValidateNickname(dto.nickname(), username);

        rateLimiter.incrementAndCheck(
            RedisKey.registerIpLimit(clientIp),
            registerMaxAttempts,
            registerWindow,
            ErrorCode.AUTH_SERVICE_UNAVAILABLE
        );

        String passwordHash = passwordEncoder.encode(dto.password());
        Instant now = ApiParamSupport.nowUtc();
        LocalDateTime nowUtc = ApiParamSupport.toUtcDateTime(now);

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordHash);
        user.setNickname(nickname);
        user.setRole(UserRole.PLAYER.code());
        user.setStatus(UserStatus.ACTIVE.code());
        user.setAuthVersion(1);
        user.setCreatedAt(nowUtc);
        user.setUpdatedAt(nowUtc);

        try {
            transactionTemplate.executeWithoutResult(status -> {
                if (existsByUsername(username)) {
                    throw new BusinessException(ErrorCode.USERNAME_EXISTS);
                }
                if (existsByEmail(email)) {
                    throw new BusinessException(ErrorCode.EMAIL_EXISTS);
                }
                userMapper.insert(user);
            });
        } catch (DuplicateKeyException ex) {
            throw resolveDuplicateUserError(username, email, ex);
        }

        return new UserProfileVO(
            user.getId(),
            user.getUsername(),
            user.getNickname(),
            UserRole.PLAYER,
            null,
            user.getEmail(),
            now,
            null
        );
    }

    @Override
    public LoginResultVO login(LoginDTO dto, String clientIp) {
        String rawIdentifier = dto.identifier() == null ? "" : dto.identifier().trim();
        if (rawIdentifier.isEmpty() || rawIdentifier.length() > 254) {
            throw ApiParamSupport.invalidField("identifier", "登录账号长度须在 1～254 字符之间");
        }
        UserInputRules.validateLoginOrOldPassword(dto.password(), "password");

        String normalizedIdentifier = rawIdentifier.toLowerCase(Locale.ROOT);
        IdentifierType type = dto.identifierType();
        String ipLimitKey = RedisKey.loginIpLimit(clientIp);
        String acctLimitKey = RedisKey.loginAccountFailureLimit(type.name(), normalizedIdentifier);

        // 先检查来源总体频率和账户失败阈值，并确保撤销安全状态可用（S1.3 API-02、S1.5 A04/A05）
        rateLimiter.incrementAndCheck(ipLimitKey, loginIpMaxAttempts, loginWindow, ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        revocationStore.ensureHealthyForIssuance();
        String reservation = rateLimiter.reserveLogin(acctLimitKey, loginAccountMaxFailures, loginWindow);
        RateLimiter.LoginOutcome outcome = RateLimiter.LoginOutcome.CANCELLED;
        try {
            User user;
            try {
                LambdaQueryWrapper<User> query = new LambdaQueryWrapper<>();
                if (type == IdentifierType.USERNAME) {
                    query.eq(User::getUsername, normalizedIdentifier);
                } else {
                    query.eq(User::getEmail, normalizedIdentifier);
                }
                user = userMapper.selectOne(query);
            } catch (DataAccessException ex) {
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }

            if (user == null) {
                passwordEncoder.matches(dto.password(), dummyPasswordHash);
                outcome = RateLimiter.LoginOutcome.FAILURE;
                throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
            }

            boolean passwordMatches = passwordEncoder.matches(dto.password(), user.getPasswordHash());
            boolean active = Integer.valueOf(UserStatus.ACTIVE.code()).equals(user.getStatus());
            if (!passwordMatches || !active) {
                outcome = RateLimiter.LoginOutcome.FAILURE;
                throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
            }

            // 条件更新 last_login_at：确保签发 JWT 使用的 status 与 auth_version 与刚验证密码的快照一致（S1.2 §5.1）
            int verifiedVersion = user.getAuthVersion();
            LocalDateTime nowUtc = ApiParamSupport.toUtcDateTime(ApiParamSupport.nowUtc());
            Integer updatedRows;
            try {
                updatedRows = transactionTemplate.execute(status -> userMapper.updateLastLoginIfUnchanged(
                    user.getId(),
                    UserStatus.ACTIVE.code(),
                    verifiedVersion,
                    nowUtc,
                    nowUtc
                ));
            } catch (DataAccessException ex) {
                throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
            }

            if (updatedRows == null || updatedRows == 0) {
                outcome = RateLimiter.LoginOutcome.FAILURE;
                throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
            }

            revocationStore.ensureHealthyForIssuance();
            JwtTokenProvider.IssuedToken token = jwtTokenProvider.issueToken(user.getId(), verifiedVersion);
            UserBriefVO brief = new UserBriefVO(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                UserRole.fromCode(user.getRole()),
                fileStorageService.resolveUrl(user.getAvatarKey())
            );
            outcome = RateLimiter.LoginOutcome.SUCCESS;
            return new LoginResultVO(token.token(), "Bearer", token.expiresInSeconds(), brief);
        } finally {
            rateLimiter.finishLogin(acctLimitKey, reservation, outcome);
        }
    }

    @Override
    public void logout(AuthenticatedUser currentUser) {
        revocationStore.revoke(currentUser.jti(), currentUser.expiresAt());
    }

    private boolean existsByUsername(String username) {
        return userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username)) > 0;
    }

    private boolean existsByEmail(String email) {
        return userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getEmail, email)) > 0;
    }

    private BusinessException resolveDuplicateUserError(String username, String email, DuplicateKeyException ex) {
        String msg = ex.getMessage() == null ? "" : ex.getMessage();
        if (msg.contains("uk_users_username")) {
            return new BusinessException(ErrorCode.USERNAME_EXISTS);
        }
        if (msg.contains("uk_users_email")) {
            return new BusinessException(ErrorCode.EMAIL_EXISTS);
        }
        if (existsByUsername(username)) {
            return new BusinessException(ErrorCode.USERNAME_EXISTS);
        }
        if (existsByEmail(email)) {
            return new BusinessException(ErrorCode.EMAIL_EXISTS);
        }
        return new BusinessException(ErrorCode.USERNAME_EXISTS);
    }
}
