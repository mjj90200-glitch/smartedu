package com.smartedu.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 诊断接口：仅当 app.diagnostics.enabled=true 时存在，用于验证错误采集链路。
 *
 * <p>默认关闭，生产环境不会注册该 Bean。E2E 启动后端时显式开启。</p>
 */
@RestController
@RequestMapping("/admin/diagnostics")
@ConditionalOnProperty(prefix = "app.diagnostics", name = "enabled", havingValue = "true")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "管理员诊断", description = "仅测试环境开启")
public class AdminDiagnosticsController {

    @PostMapping("/throw")
    @Operation(summary = "故意抛出异常，验证错误采集")
    public void throwForDiagnostics() {
        throw new IllegalStateException("diagnostics test exception");
    }
}
