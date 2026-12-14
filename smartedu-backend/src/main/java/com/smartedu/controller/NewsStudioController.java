package com.smartedu.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartedu.agent.news.NewsFetchJobService;
import com.smartedu.agent.news.NewsStudioPrompt;
import com.smartedu.agent.news.NewsStudioService;
import com.smartedu.agent.news.NewsPreferenceService;
import com.smartedu.task.NewsAutoFetchScheduler;
import com.smartedu.common.result.PageResult;
import com.smartedu.common.result.Result;
import com.smartedu.entity.News;
import com.smartedu.entity.NewsAgentPreference;
import com.smartedu.mapper.NewsAgentPreferenceMapper;
import com.smartedu.mapper.NewsMapper;
import com.smartedu.service.XiaozhiSessionService;
import com.smartedu.vo.NewsStudioItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/admin/news")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "新闻工作室", description = "小智新闻管理与推荐")
public class NewsStudioController {

    private final NewsMapper newsMapper;
    private final NewsStudioService studioService;
    private final NewsFetchJobService fetchJobService;
    private final XiaozhiSessionService sessionService;
    private final NewsAgentPreferenceMapper preferenceMapper;
    private final NewsPreferenceService preferenceService;
    private final NewsAutoFetchScheduler autoFetchScheduler;

    public NewsStudioController(NewsMapper newsMapper, NewsStudioService studioService,
                                NewsFetchJobService fetchJobService, XiaozhiSessionService sessionService,
                                NewsAgentPreferenceMapper preferenceMapper,
                                NewsPreferenceService preferenceService,
                                NewsAutoFetchScheduler autoFetchScheduler) {
        this.newsMapper = newsMapper;
        this.studioService = studioService;
        this.fetchJobService = fetchJobService;
        this.sessionService = sessionService;
        this.preferenceMapper = preferenceMapper;
        this.preferenceService = preferenceService;
        this.autoFetchScheduler = autoFetchScheduler;
    }

    @GetMapping("/list")
    @Operation(summary = "新闻工作室列表（不含归档）")
    public Result<PageResult<NewsStudioItemVO>> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<News> query = new LambdaQueryWrapper<News>()
                .ne(News::getStatus, 2)
                .eq(status != null, News::getStatus, status)
                .like(keyword != null && !keyword.isBlank(), News::getTitle, keyword)
                .orderByDesc(News::getId);
        Page<News> page = newsMapper.selectPage(new Page<>(pageNum, pageSize), query);
        return Result.success(PageResult.of(page.getRecords().stream().map(NewsStudioItemVO::from).toList(),
                page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @GetMapping("/stats")
    @Operation(summary = "工作室统计")
    public Result<Map<String, Object>> stats() {
        long published = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .eq(News::getStatus, 1).eq(News::getAiGenerated, 1));
        long pending = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .eq(News::getStatus, 3));
        long failed = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .eq(News::getStatus, 0));
        long recommended = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .eq(News::getIsRecommended, 1).eq(News::getStatus, 1));
        return Result.success(Map.of("published", published, "pending", pending,
                "failed", failed, "recommended", recommended));
    }

    @GetMapping("/{id}/preview")
    @Operation(summary = "预览 HTML")
    public Result<Map<String, Object>> preview(@PathVariable Long id) {
        News news = studioService.preview(id);
        return Result.success(Map.of(
                "id", news.getId(),
                "title", news.getTitle() == null ? "" : news.getTitle(),
                "summary", news.getSummary() == null ? "" : news.getSummary(),
                "template", news.getTemplate() == null ? "" : news.getTemplate(),
                "html", news.getContentHtml() == null ? "" : news.getContentHtml(),
                "coverUrl", news.getImageUrl() == null ? "" : news.getImageUrl()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "编辑标题/摘要/HTML")
    public Result<Void> edit(@PathVariable Long id, @RequestBody Map<String, String> body) {
        studioService.edit(id, body.get("title"), body.get("summary"), body.get("html"), body.get("template"));
        return Result.success();
    }

    @PutMapping("/{id}/recommend")
    @Operation(summary = "推荐开关/排序")
    public Result<Void> recommend(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean recommended = Boolean.TRUE.equals(body.get("recommended"));
        Integer order = body.get("order") instanceof Number n ? n.intValue() : null;
        studioService.setRecommended(id, recommended, order);
        return Result.success();
    }

    @PostMapping("/{id}/recommend/move")
    @Operation(summary = "推荐位上移/下移")
    public Result<Void> moveRecommend(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        int delta = body.get("delta") instanceof Number n ? n.intValue() : 0;
        studioService.moveRecommended(id, delta);
        return Result.success();
    }

    @PostMapping("/{id}/publish")
    @Operation(summary = "发布待确认新闻")
    public Result<Void> publish(@PathVariable Long id) {
        studioService.publishPending(id);
        return Result.success();
    }

    @PostMapping("/{id}/archive")
    @Operation(summary = "下架")
    public Result<Void> archive(@PathVariable Long id) {
        studioService.archive(id);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除")
    public Result<Void> delete(@PathVariable Long id) {
        newsMapper.deleteById(id);
        return Result.success();
    }

    @GetMapping("/recommended")
    @Operation(summary = "推荐位列表（最多 6 条）")
    public Result<List<NewsStudioItemVO>> recommended() {
        return Result.success(newsMapper.selectList(new LambdaQueryWrapper<News>()
                        .eq(News::getStatus, 1)
                        .eq(News::getIsRecommended, 1)
                        .orderByAsc(News::getRecommendOrder)
                        .orderByAsc(News::getId))
                .stream().map(NewsStudioItemVO::from).toList());
    }

    @PostMapping("/batch")
    @Operation(summary = "批量发布/下架/删除")
    public Result<Map<String, Object>> batch(@RequestBody Map<String, Object> body) {
        String action = String.valueOf(body.getOrDefault("action", ""));
        List<Long> ids = ((List<?>) body.getOrDefault("ids", List.of())).stream()
                .filter(Number.class::isInstance)
                .map(item -> ((Number) item).longValue()).toList();
        int success = 0;
        int skipped = 0;
        for (Long id : ids) {
            try {
                switch (action) {
                    case "publish" -> studioService.publishPending(id);
                    case "archive" -> studioService.archive(id);
                    case "delete" -> newsMapper.deleteById(id);
                    default -> throw new com.smartedu.common.exception.BusinessException(400, "不支持的操作");
                }
                success++;
            } catch (RuntimeException e) {
                skipped++;
            }
        }
        return Result.success(Map.of("success", success, "skipped", skipped));
    }

    @PostMapping("/{id}/retry")
    @Operation(summary = "重试失败的抓取")
    public Result<Map<String, Object>> retry(@PathVariable Long id) {
        News news = newsMapper.selectById(id);
        if (news == null || news.getSourceUrl() == null || news.getSourceUrl().isBlank()) {
            return Result.error("这条新闻没有可重试的来源");
        }
        XiaozhiSessionService.CreateSessionResult created = sessionService.createSession(
                new XiaozhiSessionService.CreateSessionCommand("新闻重试", "chat", currentUserId(),
                        NewsStudioPrompt.SYSTEM));
        sessionService.sendMessage(created.sessionId(), NewsStudioPrompt.retry(news.getSourceUrl()));
        return Result.success(Map.of("sessionId", created.sessionId()));
    }

    @GetMapping("/preferences")
    @Operation(summary = "抓取主题偏好列表")
    public Result<List<NewsAgentPreference>> preferences() {
        return Result.success(preferenceService.list(currentUserId()));
    }

    @PostMapping("/preferences")
    @Operation(summary = "新增/更新抓取主题偏好")
    public Result<NewsAgentPreference> savePreference(@RequestBody Map<String, Object> body) {
        String topic = body.get("topic") == null ? null : String.valueOf(body.get("topic"));
        Double weight = body.get("weight") instanceof Number number ? number.doubleValue() : null;
        String note = body.get("note") == null ? null : String.valueOf(body.get("note"));
        return Result.success(preferenceService.upsert(currentUserId(), topic, weight, note));
    }

    @DeleteMapping("/preferences/{id}")
    @Operation(summary = "删除抓取主题偏好")
    public Result<Void> deletePreference(@PathVariable Long id) {
        preferenceService.delete(id, currentUserId());
        return Result.success();
    }

    @GetMapping("/auto-fetch")
    @Operation(summary = "每日自动抓取状态")
    public Result<Map<String, Object>> autoFetchStatus() {
        return Result.success(autoFetchScheduler.status());
    }

    @PostMapping("/auto-fetch/run")
    @Operation(summary = "立即执行一次自动抓取（测试/补跑）")
    public Result<Map<String, Object>> runAutoFetch(@RequestBody(required = false) Map<String, Object> body) {
        Integer limit = body == null || !(body.get("limit") instanceof Number number) ? 10 : number.intValue();
        String jobId = autoFetchScheduler.run(Math.max(1, Math.min(10, limit)));
        return Result.success(Map.of("jobId", jobId));
    }

    @PostMapping("/ai/fetch")
    @Operation(summary = "智能抓取 10 条")
    public Result<Map<String, Object>> fetch(@RequestBody(required = false) Map<String, Object> body) {
        String topic = body == null || body.get("topic") == null ? null : String.valueOf(body.get("topic"));
        Integer limit = body == null || !(body.get("limit") instanceof Number n) ? null : n.intValue();
        String jobId = fetchJobService.start(topic, currentUserId(), limit);
        return Result.success(Map.of("jobId", jobId));
    }

    @GetMapping("/fetch-jobs/{id}")
    @Operation(summary = "智能抓取任务进度")
    public Result<NewsFetchJobService.Job> fetchJob(@PathVariable String id) {
        return Result.success(fetchJobService.view(id));
    }

    @PostMapping("/fetch-jobs/{id}/cancel")
    @Operation(summary = "取消智能抓取")
    public Result<Void> cancelFetchJob(@PathVariable String id) {
        fetchJobService.cancel(id);
        return Result.success();
    }

    @PostMapping("/ai/chat")
    @Operation(summary = "对话找新闻（待确认）")
    public Result<Map<String, Object>> chat(@RequestBody Map<String, String> body) {
        String text = body == null ? "" : body.getOrDefault("text", "");
        String preferences = preferenceMapper.selectList(new LambdaQueryWrapper<NewsAgentPreference>()
                        .eq(NewsAgentPreference::getAdminId, currentUserId())
                        .orderByDesc(NewsAgentPreference::getWeight).last("LIMIT 5"))
                .stream().map(NewsAgentPreference::getTopic).collect(Collectors.joining("、"));
        XiaozhiSessionService.CreateSessionResult created = sessionService.createSession(
                new XiaozhiSessionService.CreateSessionCommand("新闻对话", "chat", currentUserId(),
                        NewsStudioPrompt.SYSTEM));
        sessionService.sendMessage(created.sessionId(),
                NewsStudioPrompt.chat(preferences) + "\n管理员要求：" + text);
        return Result.success(Map.of("sessionId", created.sessionId()));
    }

    private Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof com.smartedu.security.JwtAuthenticationToken token) {
            return token.getUserId();
        }
        return null;
    }
}
