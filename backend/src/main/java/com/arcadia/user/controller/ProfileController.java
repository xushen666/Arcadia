package com.arcadia.user.controller;

import com.arcadia.common.result.Result;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.user.dto.ChangePasswordDTO;
import com.arcadia.user.dto.UpdateProfileDTO;
import com.arcadia.user.security.AuthenticatedUser;
import com.arcadia.user.service.AvatarService;
import com.arcadia.user.service.UserService;
import com.arcadia.user.vo.AvatarResultVO;
import com.arcadia.user.vo.UserProfileVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

// AI 辅助生成（S4.1）：个人中心控制器（API-04～08，权限 AUTH）。
@RestController
@RequestMapping("/api/v1/me")
public class ProfileController {
    private final UserService userService;
    private final AvatarService avatarService;

    public ProfileController(UserService userService, AvatarService avatarService) {
        this.userService = userService;
        this.avatarService = avatarService;
    }

    @GetMapping("/profile")
    public Result<UserProfileVO> getProfile() {
        long userId = AuthenticatedUser.requireCurrent().id();
        return Result.success(userService.getMyProfile(userId));
    }

    @PatchMapping("/profile")
    public Result<UserProfileVO> updateProfile(@RequestBody UpdateProfileDTO dto) {
        long userId = AuthenticatedUser.requireCurrent().id();
        return Result.success(userService.updateMyProfile(userId, dto));
    }

    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordDTO dto) {
        long userId = AuthenticatedUser.requireCurrent().id();
        userService.changeMyPassword(userId, dto);
        return Result.success(null);
    }

    @PutMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<AvatarResultVO> uploadAvatar(@RequestPart("file") MultipartFile file) {
        long userId = AuthenticatedUser.requireCurrent().id();
        return Result.success(avatarService.uploadOrReplaceAvatar(userId, file));
    }

    @DeleteMapping("/avatar")
    public Result<Void> deleteAvatar(HttpServletRequest request) {
        ApiParamSupport.assertNoRequestBody(request);
        long userId = AuthenticatedUser.requireCurrent().id();
        avatarService.deleteAvatar(userId);
        return Result.success(null);
    }
}
