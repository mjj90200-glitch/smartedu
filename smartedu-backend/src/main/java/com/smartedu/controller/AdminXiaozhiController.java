package com.smartedu.controller;

import com.smartedu.agent.news.NewsSkillPrompt;
import com.smartedu.common.result.Result;
import com.smartedu.dto.XiaozhiMessageRequest;
import com.smartedu.entity.XiaozhiEvent;
import com.smartedu.entity.XiaozhiSession;
import com.smartedu.service.XiaozhiEventService;
import com.smartedu.service.XiaozhiEventSyncService;
import com.smartedu.service.XiaozhiSessionService;
import com.smartedu.vo.XiaozhiSessionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/xiaozhi")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "小智", description = "系统智能体会话")
public class AdminXiaozhiController {

    private final XiaozhiSessionService sessionService;
    private final XiaozhiEventService eventService;
    private final XiaozhiEventSyncService eventSyncService;
    private final com.smartedu.mapper.NewsMapper newsMapper;

    public AdminXiaozhiController(XiaozhiSessionService sessionService,
                                  XiaozhiEventService eventService,
                                  XiaozhiEventSyncService eventSyncService,
                                  com.smartedu.mapper.NewsMapper newsMapper) {
        this.sessionService = sessionService;
        this.eventService = eventService;
        this.eventSyncService = eventSyncService;
        this.newsMapper = newsMapper;
    }

    @PostMapping("/sessions")
    @Operation(summary = "创建小智会话")
    public Result<Map<String, Object>> createSession(@RequestBody(required = false) Map<String, String> body) {
        String title = body == null ? null : body.getOrDefault("title", "新闻任务");
        XiaozhiSessionService.CreateSessionResult result = sessionService.createSession(
                new XiaozhiSessionService.CreateSessionCommand(title, "manual", currentUserId(), NewsSkillPrompt.SYSTEM));
        return Result.success(Map.of("sessionId", result.sessionId()));
    }

    @GetMapping("/sessions")
    @Operation(summary = "会话列表")
    public Result<List<XiaozhiSessionVO>> sessions() {
        return Result.success(sessionService.listSessions().stream().map(XiaozhiSessionVO::from).toList());
    }

    @GetMapping("/sessions/{id}/events")
    @Operation(summary = "会话事件")
    public Result<List<XiaozhiEvent>> events(@PathVariable Long id,
                                             @RequestParam(defaultValue = "0") Long after) {
        sessionService.getById(id);
        eventSyncService.sync(id);
        return Result.success(eventService.list(id, after));
    }

    @GetMapping("/drafts")
    @Operation(summary = "AI 新闻草稿")
    public Result<List<Map<String, Object>>> drafts() {
        return Result.success(newsMapper.selectList(
                        new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.smartedu.entity.News>()
                                .eq(com.smartedu.entity.News::getStatus, 0)
                                .orderByDesc(com.smartedu.entity.News::getId)
                                .last("LIMIT 20"))
                .stream().map(news -> Map.<String, Object>of(
                        "id", news.getId(),
                        "title", news.getTitle(),
                        "sourceUrl", news.getSourceUrl() == null ? "" : news.getSourceUrl(),
                        "confidence", news.getConfidence() == null ? 0 : news.getConfidence(),
                        "createdAt", news.getCreateTime() == null ? "" : news.getCreateTime().toString()))
                .toList());
    }

    @PostMapping("/sessions/{id}/messages")
    @Operation(summary = "给小智发消息")
    public Result<Void> message(@PathVariable Long id, @Valid @RequestBody XiaozhiMessageRequest request) {
        sessionService.sendMessage(id, request.getText());
        return Result.success();
    }

    @PostMapping("/sessions/{id}/cancel")
    @Operation(summary = "取消会话")
    public Result<Void> cancel(@PathVariable Long id) {
        sessionService.cancel(id);
        return Result.success();
    }

    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof com.smartedu.security.JwtAuthenticationToken token) {
            return token.getUserId();
        }
        return null;
    }
}
