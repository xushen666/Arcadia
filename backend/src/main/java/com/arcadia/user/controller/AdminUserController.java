package com.arcadia.user.controller;

import com.arcadia.common.result.PageResult;
import com.arcadia.common.result.Result;
import com.arcadia.common.web.ApiParamSupport;
import com.arcadia.user.dto.UpdateUserStatusDTO;
import com.arcadia.user.dto.UserQueryDTO;
import com.arcadia.user.enums.UserStatus;
import com.arcadia.user.service.UserService;
import com.arcadia.user.vo.AdminUserVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// AI 辅助生成（S4.1）：后台客户管理控制器（API-09～11，权限 ADMIN）。
@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {
    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public Result<PageResult<AdminUserVO>> listUsers(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) UserStatus status,
        @RequestParam(required = false) String startAt,
        @RequestParam(required = false) String endAt,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer pageSize,
        @RequestParam(required = false) String sortBy
    ) {
        UserQueryDTO query = new UserQueryDTO(keyword, status, startAt, endAt, page, pageSize, sortBy);
        return Result.success(userService.listAdminUsers(query));
    }

    @GetMapping("/{userId}")
    public Result<AdminUserVO> getUser(@PathVariable String userId) {
        long parsedId = ApiParamSupport.parseId(userId, "userId");
        return Result.success(userService.getAdminUser(parsedId));
    }

    @PatchMapping("/{userId}/status")
    public Result<AdminUserVO> updateStatus(
        @PathVariable String userId,
        @Valid @RequestBody UpdateUserStatusDTO dto
    ) {
        long parsedId = ApiParamSupport.parseId(userId, "userId");
        return Result.success(userService.updateAdminUserStatus(parsedId, dto));
    }
}
