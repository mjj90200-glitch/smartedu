package com.smartedu.agent.news;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.entity.News;
import com.smartedu.mapper.NewsMapper;
import com.smartedu.service.XiaozhiSessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 智能抓取：每条新闻一个独立小智会话，并发 2，逐条记录状态。
 */
@Service
public class NewsFetchJobService {

    private static final Logger log = LoggerFactory.getLogger(NewsFetchJobService.class);

    private static final int MAX_ITEMS = 10;
    private static final int DAILY_LIMIT = 20;
    private static final long SESSION_TIMEOUT_MS = 6 * 60 * 1000L;

    private final IthomeFeedClient feedClient;
    private final NewsMapper newsMapper;
    private final XiaozhiSessionService sessionService;
    private final com.smartedu.agent.runtime.XiaozhiRuntime runtime;
    private final NewsStudioService studioService;
    private final NewsPreferenceService preferenceService;
    private final SearchClient searchClient;

    private final Map<String, Job> jobs = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "news-fetch");
        thread.setDaemon(true);
        return thread;
    });

    public NewsFetchJobService(IthomeFeedClient feedClient, NewsMapper newsMapper,
                               XiaozhiSessionService sessionService,
                               com.smartedu.agent.runtime.XiaozhiRuntime runtime,
                               NewsStudioService studioService,
                               NewsPreferenceService preferenceService,
                               SearchClient searchClient) {
        this.feedClient = feedClient;
        this.newsMapper = newsMapper;
        this.sessionService = sessionService;
        this.runtime = runtime;
        this.studioService = studioService;
        this.preferenceService = preferenceService;
        this.searchClient = searchClient;
    }

    public static class Item {
        public String url;
        public String title;
        public String status = "queued";
        public Long newsId;
        public String error;

        Item(String url, String title) {
            this.url = url;
            this.title = title;
        }
    }

    public static class Job {
        public String id;
        public String status = "running";
        public List<Item> items = new ArrayList<>();
        public int done;
        public long startedAt = System.currentTimeMillis();
        final Map<Long, String> activeSessions = new ConcurrentHashMap<>();
        volatile boolean cancelled;
    }

    public String start(String topic, Long adminId, Integer limit) {
        long today = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .eq(News::getAiGenerated, 1)
                .ge(News::getPublishTime, LocalDate.now().atStartOfDay()));
        if (today >= DAILY_LIMIT) {
            throw new BusinessException(400, "今日 AI 新闻已达 20 条上限");
        }
        int size = limit == null ? MAX_ITEMS : Math.max(1, Math.min(MAX_ITEMS, limit));
        String effectiveTopic = topic;
        if (effectiveTopic == null || effectiveTopic.isBlank()) {
            effectiveTopic = preferenceService.topics(adminId);
            if (effectiveTopic.isBlank()) {
                effectiveTopic = preferenceService.topics(null);
            }
        }
        List<IthomeFeedClient.SourceItem> candidates = candidates(effectiveTopic);
        Job job = new Job();
        job.id = UUID.randomUUID().toString();
        for (IthomeFeedClient.SourceItem candidate : candidates) {
            if (job.items.size() >= size) break;
            long exists = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                    .eq(News::getSourceUrl, candidate.url()));
            if (exists == 0) {
                job.items.add(new Item(candidate.url(), candidate.title()));
            }
        }
        if (job.items.isEmpty()) {
            throw new BusinessException(400, "IT之家暂时没有可抓取的新文章");
        }
        jobs.put(job.id, job);
        for (Item item : job.items) {
            String finalTopic = effectiveTopic;
            executor.submit(() -> process(job, item, finalTopic, adminId));
        }
        return job.id;
    }

    private List<IthomeFeedClient.SourceItem> candidates(String topic) {
        if (topic != null && !topic.isBlank()) {
            try {
                var raw = searchClient.search(topic + " IT之家", 30);
                log.info("偏好选稿 topic={} raw={}", topic, raw.size());
                List<IthomeFeedClient.SourceItem> matched = raw.stream()
                        .filter(result -> result.url().contains("ithome.com/") && result.url().endsWith(".htm"))
                        .map(result -> new IthomeFeedClient.SourceItem(result.title(), result.url(), ""))
                        .distinct()
                        .toList();
                if (!matched.isEmpty()) {
                    return matched;
                }
            } catch (Exception e) {
                log.warn("偏好搜索失败，回退 IT之家 最新列表: {}", e.getMessage());
            }
        }
        return feedClient.list(40);
    }

    private void process(Job job, Item item, String topic, Long adminId) {
        if (job.cancelled) {
            item.status = "cancelled";
            countDone(job);
            return;
        }
        item.status = "running";
        Long sessionId = null;
        try {
            XiaozhiSessionService.CreateSessionResult created = sessionService.createSession(
                    new XiaozhiSessionService.CreateSessionCommand("智能抓取", "batch", adminId,
                            NewsStudioPrompt.SYSTEM));
            sessionId = created.sessionId();
            var session = sessionService.getById(sessionId);
            job.activeSessions.put(sessionId, session.getRuntimeSessionId());
            sessionService.sendMessage(sessionId, NewsStudioPrompt.batchItem(item.url, topic));

            long deadline = System.currentTimeMillis() + SESSION_TIMEOUT_MS;
            while (System.currentTimeMillis() < deadline) {
                if (job.cancelled) {
                    item.status = "cancelled";
                    return;
                }
                var events = runtime.events(session.getRuntimeSessionId(), 0);
                if (events.stream().anyMatch(event -> "turn/end".equals(event.type()))) {
                    break;
                }
                Thread.sleep(2500);
            }

            News saved = newsMapper.selectOne(new LambdaQueryWrapper<News>()
                    .eq(News::getSourceUrl, item.url).last("LIMIT 1"));
            if (saved != null && Integer.valueOf(1).equals(saved.getStatus())) {
                item.status = "published";
                item.newsId = saved.getId();
            } else {
                item.status = "failed";
                item.error = "小智未返回已发布新闻";
                studioService.recordFailure(item.url, item.title, item.error, sessionId);
            }
        } catch (Exception e) {
            item.status = "failed";
            item.error = e.getMessage() == null ? "抓取失败" : e.getMessage();
            try {
                studioService.recordFailure(item.url, item.title, item.error, sessionId);
            } catch (Exception ignored) {
                // 失败行不是关键路径
            }
        } finally {
            if (sessionId != null) {
                job.activeSessions.remove(sessionId);
                try {
                    sessionService.cancel(sessionId);
                } catch (Exception ignored) {
                    // 会话可能已结束
                }
            }
            countDone(job);
        }
    }

    private synchronized void countDone(Job job) {
        job.done = (int) job.items.stream()
                .filter(item -> "published".equals(item.status) || "failed".equals(item.status)
                        || "cancelled".equals(item.status))
                .count();
        if (job.done >= job.items.size()) {
            job.status = job.cancelled ? "cancelled" : "done";
        }
    }

    public Job view(String id) {
        Job job = jobs.get(id);
        if (job == null) {
            throw new BusinessException(404, "抓取任务不存在");
        }
        return job;
    }

    public void cancel(String id) {
        Job job = view(id);
        job.cancelled = true;
        job.status = "cancelled";
        for (String runtimeId : job.activeSessions.values()) {
            try {
                runtime.cancel(runtimeId);
            } catch (Exception ignored) {
                // 尽力取消
            }
        }
        for (Item item : job.items) {
            if ("queued".equals(item.status) || "running".equals(item.status)) {
                item.status = "cancelled";
            }
        }
        countDone(job);
    }
}
