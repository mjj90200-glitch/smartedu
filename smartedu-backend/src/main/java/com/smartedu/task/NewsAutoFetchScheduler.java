package com.smartedu.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.agent.news.NewsFetchJobService;
import com.smartedu.entity.User;
import com.smartedu.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 每天 12:00 自动抓取 10 条 AI 新闻并直接发布。
 * 失败不影响下一次；同一自然日只自动执行一次。
 */
@Component
public class NewsAutoFetchScheduler {

    private static final Logger log = LoggerFactory.getLogger(NewsAutoFetchScheduler.class);

    private final NewsFetchJobService fetchJobService;
    private final UserMapper userMapper;
    private final boolean enabled;
    private final String cron;
    private final AtomicReference<LocalDate> lastRun = new AtomicReference<>();
    private final AtomicReference<String> lastJobId = new AtomicReference<>();

    public NewsAutoFetchScheduler(NewsFetchJobService fetchJobService, UserMapper userMapper,
                                  @Value("${news.auto-fetch.enabled:true}") boolean enabled,
                                  @Value("${news.auto-fetch.cron:0 0 12 * * ?}") String cron) {
        this.fetchJobService = fetchJobService;
        this.userMapper = userMapper;
        this.enabled = enabled;
        this.cron = cron;
    }

    @Scheduled(cron = "${news.auto-fetch.cron:0 0 12 * * ?}", zone = "Asia/Shanghai")
    public void scheduled() {
        if (!enabled || LocalDate.now().equals(lastRun.get())) {
            return;
        }
        try {
            String jobId = run(10);
            lastRun.set(LocalDate.now());
            log.info("12:00 自动抓取已启动，jobId={}", jobId);
        } catch (Exception e) {
            log.error("12:00 自动抓取失败", e);
        }
    }

    public String run(int limit) {
        Long adminId = resolveAdminId();
        String jobId = fetchJobService.start(null, adminId, limit);
        lastJobId.set(jobId);
        lastRun.set(LocalDate.now());
        return jobId;
    }

    public Map<String, Object> status() {
        return Map.of(
                "enabled", enabled,
                "cron", cron,
                "lastRun", lastRun.get() == null ? "" : lastRun.get().toString(),
                "lastJobId", lastJobId.get() == null ? "" : lastJobId.get());
    }

    private Long resolveAdminId() {
        User admin = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "ADMIN")
                .orderByAsc(User::getId)
                .last("LIMIT 1"));
        return admin == null ? null : admin.getId();
    }
}
