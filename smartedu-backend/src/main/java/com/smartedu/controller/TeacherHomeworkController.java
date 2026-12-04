package com.smartedu.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartedu.common.result.PageResult;
import com.smartedu.common.result.Result;
import com.smartedu.security.JwtAuthenticationToken;
import com.smartedu.service.HomeworkAnalysisService;
import com.smartedu.service.HomeworkService;
import com.smartedu.vo.AutoGradeResultVO;
import com.smartedu.vo.HomeworkAiAnalysisVO;
import com.smartedu.vo.HomeworkDetailVO;
import com.smartedu.vo.HomeworkPublishVO;
import com.smartedu.vo.RemindResultVO;
import com.smartedu.vo.HomeworkStatisticsVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 教师作业控制器 - 简化版
 * @author SmartEdu Team
 */
@Tag(name = "教师 - 作业管理", description = "教师端作业创建、发布、批改等管理功能")
@RestController
@RequestMapping("/teacher/homework")
public class TeacherHomeworkController {

    private final HomeworkService homeworkService;
    private final HomeworkAnalysisService homeworkAnalysisService;

    public TeacherHomeworkController(HomeworkService homeworkService,
                                      HomeworkAnalysisService homeworkAnalysisService) {
        this.homeworkService = homeworkService;
        this.homeworkAnalysisService = homeworkAnalysisService;
    }

    @GetMapping("/list")
    @Operation(summary = "获取作业列表", description = "分页查询教师创建的作业列表")
    public Result<PageResult<HomeworkDetailVO>> getHomeworkList(
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long teacherId = getUserId(userDetails);
        Page<HomeworkDetailVO> page = homeworkService.getHomeworkList(teacherId, courseId, status, pageNum, pageSize);

        return Result.success("获取成功", PageResult.from(page));
    }

    @PostMapping("/quick-publish")
    @Operation(summary = "上传文档直接发布作业", description = "读取文档创建作业并立即发布，同时异步生成 AI 解析")
    public Result<HomeworkPublishVO> publishWithDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam("title") String title,
            @RequestParam("courseId") Long courseId,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "startTime", required = false) String startTime,
            @RequestParam(value = "endTime", required = false) String endTime,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            if (!hasAnyRole(userDetails, "ROLE_TEACHER", "ROLE_ADMIN")) {
                return Result.forbidden("只有教师可以发布作业");
            }
            Long teacherId = getUserId(userDetails);
            Map<String, Object> published = homeworkService.publishWithDocument(
                    file, title, courseId, description, startTime, endTime, teacherId);

            HomeworkPublishVO vo = new HomeworkPublishVO();
            vo.setId((Long) published.get("id"));
            vo.setTitle((String) published.get("title"));
            vo.setAttachmentUrl((String) published.get("attachmentUrl"));
            vo.setAttachmentName((String) published.get("attachmentName"));
            vo.setMessage((String) published.get("message"));
            return Result.success("发布成功", vo);
        } catch (Exception e) {
            return Result.error("发布失败: " + e.getMessage());
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取作业详情", description = "获取作业详细信息")
    public Result<HomeworkDetailVO> getHomeworkDetail(@PathVariable Long id) {
        HomeworkDetailVO detail = homeworkService.getHomeworkDetail(id);
        if (detail == null) {
            return Result.error("作业不存在");
        }
        return Result.success("获取成功", detail);
    }

    @GetMapping("/{id}/submissions")
    @Operation(summary = "获取作业提交列表", description = "获取学生提交列表")
    public Result<PageResult<Map<String, Object>>> getSubmissions(
            @PathVariable Long id,
            @RequestParam(required = false) Integer gradeStatus,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<Map<String, Object>> page = homeworkService.getSubmissions(id, gradeStatus, pageNum, pageSize);

        return Result.success("获取成功", PageResult.from(page));
    }

    @PostMapping("/{id}/auto-grade")
    @Operation(summary = "AI 批改作业", description = "使用 AI 自动批改学生提交")
    public Result<AutoGradeResultVO> autoGradeHomework(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            Long teacherId = getUserId(userDetails);
            Map<String, Object> result = homeworkService.autoGradeHomework(id, teacherId);

            AutoGradeResultVO vo = new AutoGradeResultVO();
            vo.setGradedCount((Integer) result.get("gradedCount"));
            vo.setMessage((String) result.get("message"));
            return Result.success("自动批改完成", vo);
        } catch (Exception e) {
            org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(TeacherHomeworkController.class);
            logger.error("AI 批改作业失败：homeworkId={}, error={}", id, e.getMessage(), e);
            throw e;
        }
    }

    @PostMapping("/{submissionId}/grade")
    @Operation(summary = "批改单个提交", description = "教师手动批改学生提交")
    public Result<Void> gradeSubmission(
            @PathVariable Long submissionId,
            @RequestParam Double score,
            @RequestParam(required = false) String comment,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long teacherId = getUserId(userDetails);
        homeworkService.gradeSingleSubmission(submissionId, score, comment, teacherId);
        return Result.success("批改成功");
    }

    @GetMapping("/{id}/ai-analysis")
    @Operation(summary = "获取 AI 解析内容", description = "获取作业的 AI 解析内容，用于教师审核")
    public Result<HomeworkAiAnalysisVO> getAiAnalysis(@PathVariable Long id) {
        try {
            Map<String, Object> analysis = homeworkAnalysisService.getAnalysis(id);

            HomeworkAiAnalysisVO vo = new HomeworkAiAnalysisVO();
            vo.setHomeworkId((Long) analysis.get("homeworkId"));
            vo.setTitle((String) analysis.get("title"));
            vo.setAiAnalysisStatus((Integer) analysis.get("aiAnalysisStatus"));
            vo.setAiAnalysisContent((String) analysis.get("aiAnalysisContent"));
            vo.setTeacherEditedAnalysis((String) analysis.get("teacherEditedAnalysis"));
            return Result.success("获取成功", vo);
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/ai-analysis/approve")
    @Operation(summary = "审核并发布解析", description = "教师审核 AI 解析并发布，可选择性修改内容")
    public Result<Void> approveAiAnalysis(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            // 从 RequestBody 中获取 editedContent（避免 URL 过长导致 431 错误）
            String editedContent = body != null ? body.get("editedContent") : null;
            Long teacherId = getUserId(userDetails);
            homeworkAnalysisService.approveAnalysis(id, editedContent, teacherId);
            return Result.success("解析已发布");
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/ai-analysis/retry")
    @Operation(summary = "重新生成解析", description = "AI 解析生成失败后，重新触发生成")
    public Result<Void> retryAiAnalysis(@PathVariable Long id) {
        try {
            homeworkAnalysisService.retryGenerateAnalysis(id);
            return Result.success("已重新触发 AI 解析生成");
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }

    // ==================== 测试接口 ====================

    @DeleteMapping("/{id}")
    @Operation(summary = "删除作业", description = "删除作业及其关联的提交记录")
    public Result<Void> deleteHomework(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long teacherId = getUserId(userDetails);
        homeworkService.deleteHomework(id, teacherId);
        return Result.success("删除成功");
    }

    @GetMapping("/analysis/overview")
    @Operation(summary = "教师学情分析总览", description = "按课程查看作业完成情况、成绩分析和需提醒学生")
    public Result<Map<String, Object>> getAnalysisOverview(
            @RequestParam Long courseId,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long teacherId = getUserId(userDetails);
        return Result.success("获取成功", homeworkService.getTeacherAnalysisOverview(teacherId, courseId));
    }

    @GetMapping("/analysis/student/{studentId}")
    @Operation(summary = "教师查看单个学生学情分析")
    public Result<Map<String, Object>> getStudentAnalysisDetail(
            @PathVariable Long studentId,
            @RequestParam Long courseId,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long teacherId = getUserId(userDetails);
        return Result.success("获取成功", homeworkService.getStudentAnalysisDetail(teacherId, courseId, studentId));
    }

    @PostMapping("/analysis/remind")
    @Operation(summary = "提醒学生关注学习情况")
    public Result<RemindResultVO> remindStudents(
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long teacherId = getUserId(userDetails);
        Number courseIdValue = (Number) body.get("courseId");
        if (courseIdValue == null) {
            return Result.error("courseId 不能为空");
        }

        java.util.List<Long> studentIds = new java.util.ArrayList<>();
        Object rawStudentIds = body.get("studentIds");
        if (rawStudentIds instanceof java.util.List<?>) {
            for (Object item : (java.util.List<?>) rawStudentIds) {
                if (item instanceof Number) {
                    studentIds.add(((Number) item).longValue());
                }
            }
        }

        String message = body.get("message") == null ? null : String.valueOf(body.get("message"));
        Map<String, Object> result = homeworkService.remindStudents(
            teacherId,
            courseIdValue.longValue(),
            studentIds,
            message
        );

        RemindResultVO vo = new RemindResultVO();
        vo.setCourseId((Long) result.get("courseId"));
        vo.setRemindedCount((Integer) result.get("remindedCount"));
        vo.setStudentNames((List<String>) result.get("studentNames"));
        vo.setMessage((String) result.get("message"));
        return Result.success("提醒成功", vo);
    }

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

    private boolean hasAnyRole(UserDetails userDetails, String... roles) {
        if (userDetails == null) {
            return false;
        }
        java.util.Set<String> granted = userDetails.getAuthorities().stream()
                .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                .collect(java.util.stream.Collectors.toSet());
        for (String role : roles) {
            if (granted.contains(role)) {
                return true;
            }
        }
        return false;
    }
}
