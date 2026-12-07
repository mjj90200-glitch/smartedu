package com.smartedu.controller;

import com.smartedu.common.result.PageResult;
import com.smartedu.common.result.Result;
import com.smartedu.service.AdminErrorService;
import com.smartedu.service.AdminStatsService;
import com.smartedu.vo.AdminOverviewVO;
import com.smartedu.vo.AppErrorLogVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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

    public AdminController(AdminStatsService statsService, AdminErrorService errorService) {
        this.statsService = statsService;
        this.errorService = errorService;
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
}
