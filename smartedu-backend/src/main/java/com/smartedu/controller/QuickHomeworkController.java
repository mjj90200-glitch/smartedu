package com.smartedu.controller;

import com.smartedu.common.result.Result;
import com.smartedu.security.JwtAuthenticationToken;
import com.smartedu.service.QuickHomeworkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 快速作业控制器
 * 简化的作业发布和提交流程
 * @author SmartEdu Team
 */
@Tag(name = "快速作业", description = "简化的作业发布和提交")
@RestController
@RequestMapping("/homework")
public class QuickHomeworkController {

    private final QuickHomeworkService quickHomeworkService;

    public QuickHomeworkController(QuickHomeworkService quickHomeworkService) {
        this.quickHomeworkService = quickHomeworkService;
    }

    // ==================== 教师端 ====================

    /**
     * 快速发布作业（教师）
     */
    @PostMapping("/teacher/quick-publish")
    @Operation(summary = "快速发布作业", description = "上传文档并直接发布作业")
    public Result<Map<String, Object>> quickPublish(
            @RequestParam("file") MultipartFile file,
            @RequestParam("title") String title,
            @RequestParam("courseId") Long courseId,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "startTime", required = false) String startTime,
            @RequestParam(value = "endTime", required = false) String endTime,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            Long teacherId = getUserId(userDetails);
            Map<String, Object> result = quickHomeworkService.quickPublish(file, title, courseId, description, startTime, endTime, teacherId);
            return Result.success("发布成功", result);
        } catch (Exception e) {
            return Result.error("发布失败: " + e.getMessage());
        }
    }

    // ==================== 工具方法 ====================

    private Long getUserId(UserDetails userDetails) {
        if (userDetails == null) {
            throw new RuntimeException("未登录");
        }
        org.springframework.security.core.Authentication authentication =
            org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken) {
            return ((JwtAuthenticationToken) authentication).getUserId();
        }
        throw new RuntimeException("用户认证信息异常");
    }
}