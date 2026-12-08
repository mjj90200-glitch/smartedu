package com.smartedu.agent.news;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.entity.News;
import com.smartedu.entity.NewsAgentPreference;
import com.smartedu.mapper.NewsAgentPreferenceMapper;
import com.smartedu.mapper.NewsMapper;
import com.smartedu.service.XiaozhiSessionService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 智能抓取：创建一个小智会话执行批量抓取，返回会话 ID 供前端看进度。
 */
@Service
public class NewsFetchOrchestrator {

    private static final int DAILY_LIMIT = 20;

    private final XiaozhiSessionService sessionService;
    private final NewsAgentPreferenceMapper preferenceMapper;
    private final NewsMapper newsMapper;

    public NewsFetchOrchestrator(XiaozhiSessionService sessionService,
                                 NewsAgentPreferenceMapper preferenceMapper,
                                 NewsMapper newsMapper) {
        this.sessionService = sessionService;
        this.preferenceMapper = preferenceMapper;
        this.newsMapper = newsMapper;
    }

    public Long start(String topic, Long adminId) {
        return start(topic, adminId, 10);
    }

    public Long start(String topic, Long adminId, Integer limit) {
        int batchSize = limit == null ? 10 : Math.max(1, Math.min(10, limit));
        long today = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .eq(News::getAiGenerated, 1)
                .ge(News::getPublishTime, LocalDate.now().atStartOfDay()));
        if (today >= DAILY_LIMIT) {
            throw new BusinessException(400, "今日 AI 新闻已达 20 条上限");
        }
        String preferences = preferenceMapper.selectList(new LambdaQueryWrapper<NewsAgentPreference>()
                        .eq(NewsAgentPreference::getAdminId, adminId)
                        .orderByDesc(NewsAgentPreference::getWeight).last("LIMIT 5"))
                .stream().map(NewsAgentPreference::getTopic).collect(Collectors.joining("、"));

        XiaozhiSessionService.CreateSessionResult created = sessionService.createSession(
                new XiaozhiSessionService.CreateSessionCommand("智能抓取", "batch", adminId,
                        NewsStudioPrompt.SYSTEM));
        sessionService.sendMessage(created.sessionId(),
                NewsStudioPrompt.batch(topic, preferences, batchSize));
        return created.sessionId();
    }
}
