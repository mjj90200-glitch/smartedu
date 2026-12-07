package com.smartedu.controller;

import com.smartedu.common.exception.BusinessException;
import com.smartedu.common.result.PageResult;
import com.smartedu.common.result.Result;
import com.smartedu.dto.AdminCreateUserRequest;
import com.smartedu.dto.AdminResetPasswordRequest;
import com.smartedu.dto.AdminRoleUpdateRequest;
import com.smartedu.dto.AdminStatusUpdateRequest;
import com.smartedu.security.JwtAuthenticationToken;
import com.smartedu.service.AdminErrorService;
import com.smartedu.service.AdminStatsService;
import com.smartedu.service.AdminUserService;
import com.smartedu.vo.AdminOverviewVO;
import com.smartedu.vo.AdminUserVO;
import com.smartedu.vo.AppErrorLogVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 管理员运维台接口。仅 ADMIN 可访问。
 */
@RestController
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "管理员运维台", description = "概览、错误日志、用户管理")
public class AdminController {

    private final AdminStatsService statsService;
    private final AdminErrorService errorService;
    private final AdminUserService userService;

    public AdminController(AdminStatsService statsService,
                           AdminErrorService errorService,
                           AdminUserService userService) {
        this.statsService = statsService;
        this.errorService = errorService;
        this.userService = userService;
    }

    @GetMapping("/overview")
    @Operation(summary = "运维台概览")
    public Result<AdminOverviewVO> overview() {
        return Result.success(statsService.getOverview());
    }

    @GetMapping("/errors")
    @Operation(summary = "错误日志分页（不含堆栈）")
    public Result<PageResult<AppErrorLogVO>> errors(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String path,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.success(errorService.list(pageNum, pageSize, path, from, to));
    }

    @GetMapping("/errors/{id}")
    @Operation(summary = "错误日志详情（含堆栈）")
    public Result<AppErrorLogVO> errorDetail(@PathVariable Long id) {
        return Result.success(errorService.detail(id));
    }
    @GetMapping("/users")
    @Operation(summary = "用户分页")
    public Result<PageResult<AdminUserVO>> users(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Integer status) {
        return Result.success(userService.list(pageNum, pageSize, keyword, role, status));
    }

    @PostMapping("/users")
    @Operation(summary = "新建账号")
    public Result<Long> createUser(@Valid @RequestBody AdminCreateUserRequest request) {
        return Result.success("创建成功", userService.create(request));
    }

    @PutMapping("/users/{id}/role")
    @Operation(summary = "修改角色")
    public Result<Void> changeRole(@PathVariable Long id, @Valid @RequestBody AdminRoleUpdateRequest request) {
        userService.changeRole(id, request.getRole(), currentUserId());
        return Result.success("角色已更新", null);
    }

    @PutMapping("/users/{id}/status")
    @Operation(summary = "启用/禁用")
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody AdminStatusUpdateRequest request) {
        userService.changeStatus(id, request.getStatus(), currentUserId());
        return Result.success("状态已更新", null);
    }

    @PutMapping("/users/{id}/password")
    @Operation(summary = "重置密码")
    public Result<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody AdminResetPasswordRequest request) {
        userService.resetPassword(id, request.getNewPassword());
        return Result.success("密码已重置", null);
    }

    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            return token.getUserId();
        }
        throw new BusinessException(401, "未登录");
    }
}
