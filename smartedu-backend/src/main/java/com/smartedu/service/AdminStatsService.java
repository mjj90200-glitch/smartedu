package com.smartedu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.entity.AppErrorLog;
import com.smartedu.entity.Homework;
import com.smartedu.entity.HomeworkSubmission;
import com.smartedu.entity.News;
import com.smartedu.entity.User;
import com.smartedu.entity.VideoPost;
import com.smartedu.mapper.AppErrorLogMapper;
import com.smartedu.mapper.HomeworkMapper;
import com.smartedu.mapper.HomeworkSubmissionMapper;
import com.smartedu.mapper.NewsMapper;
import com.smartedu.mapper.UserMapper;
import com.smartedu.mapper.VideoPostMapper;
import com.smartedu.vo.AdminOverviewVO;
import com.smartedu.vo.AppErrorLogVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 管理员运维台概览聚合（只读）。
 *
 * <p>口径见设计文档 §5.5：用户含禁用但单列启用/禁用；作业 published 为 status IN (1,2,3)；
 * 新闻 today 按入库时间；趋势为最近 7 个自然日。</p>
 */
@Service
public class AdminStatsService {

    private static final Logger log = LoggerFactory.getLogger(AdminStatsService.class);

    private static final int TREND_DAYS = 7;
    private static final int RECENT_ERROR_LIMIT = 5;

    private final UserMapper userMapper;
    private final HomeworkMapper homeworkMapper;
    private final HomeworkSubmissionMapper submissionMapper;
    private final VideoPostMapper videoPostMapper;
    private final NewsMapper newsMapper;
    private final AppErrorLogMapper errorLogMapper;

    /** 缺表时只告警一次，避免每个请求刷日志 */
    private final AtomicBoolean errorTableWarned = new AtomicBoolean(false);

    public AdminStatsService(UserMapper userMapper,
                             HomeworkMapper homeworkMapper,
                             HomeworkSubmissionMapper submissionMapper,
                             VideoPostMapper videoPostMapper,
                             NewsMapper newsMapper,
                             AppErrorLogMapper errorLogMapper) {
        this.userMapper = userMapper;
        this.homeworkMapper = homeworkMapper;
        this.submissionMapper = submissionMapper;
        this.videoPostMapper = videoPostMapper;
        this.newsMapper = newsMapper;
        this.errorLogMapper = errorLogMapper;
    }

    public AdminOverviewVO getOverview() {
        LocalDate today = LocalDate.now();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime trendStart = today.minusDays(TREND_DAYS - 1L).atStartOfDay();

        AdminOverviewVO vo = new AdminOverviewVO();
        vo.setUserStats(buildUserStats(todayStart));
        vo.setHomeworkStats(buildHomeworkStats());
        vo.setVideoStats(buildVideoStats());
        vo.setNewsStats(buildNewsStats(todayStart));
        vo.setTrend(buildTrend(today, trendStart));
        vo.setRecentErrors(recentErrors());
        return vo;
    }

    private AdminOverviewVO.UserStats buildUserStats(LocalDateTime todayStart) {
        AdminOverviewVO.UserStats stats = new AdminOverviewVO.UserStats();
        stats.setTotal(userMapper.selectCount(null));
        stats.setEnabledCount(userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getStatus, 1)));
        stats.setDisabledCount(userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getStatus, 0)));
        stats.setStudentCount(userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "STUDENT")));
        stats.setTeacherCount(userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "TEACHER")));
        stats.setAdminCount(userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "ADMIN")));
        stats.setNewToday(userMapper.selectCount(new LambdaQueryWrapper<User>()
                .ge(User::getCreatedAt, todayStart)));
        return stats;
    }

    private AdminOverviewVO.HomeworkStats buildHomeworkStats() {
        AdminOverviewVO.HomeworkStats stats = new AdminOverviewVO.HomeworkStats();
        stats.setTotal(homeworkMapper.selectCount(null));
        stats.setPublished(homeworkMapper.selectCount(new LambdaQueryWrapper<Homework>()
                .in(Homework::getStatus, 1, 2, 3)));
        stats.setPendingGrading(submissionMapper.selectCount(new LambdaQueryWrapper<HomeworkSubmission>()
                .eq(HomeworkSubmission::getGradeStatus, 1)));
        return stats;
    }

    private AdminOverviewVO.VideoStats buildVideoStats() {
        AdminOverviewVO.VideoStats stats = new AdminOverviewVO.VideoStats();
        stats.setPending(videoPostMapper.selectCount(new LambdaQueryWrapper<VideoPost>()
                .eq(VideoPost::getStatus, 0)));
        stats.setApproved(videoPostMapper.selectCount(new LambdaQueryWrapper<VideoPost>()
                .eq(VideoPost::getStatus, 1)));
        return stats;
    }

    private AdminOverviewVO.NewsStats buildNewsStats(LocalDateTime todayStart) {
        AdminOverviewVO.NewsStats stats = new AdminOverviewVO.NewsStats();
        stats.setTotal(newsMapper.selectCount(null));
        stats.setToday(newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .ge(News::getCreateTime, todayStart)));
        return stats;
    }

    private List<AdminOverviewVO.TrendPoint> buildTrend(LocalDate today, LocalDateTime trendStart) {
        Map<LocalDate, long[]> byDate = new LinkedHashMap<>();
        for (int i = TREND_DAYS - 1; i >= 0; i--) {
            byDate.put(today.minusDays(i), new long[2]);
        }

        List<User> trendUsers = userMapper.selectList(new LambdaQueryWrapper<User>()
                .select(User::getCreatedAt)
                .ge(User::getCreatedAt, trendStart));
        for (User user : trendUsers) {
            LocalDateTime createdAt = user.getCreatedAt();
            if (createdAt != null && !createdAt.isBefore(trendStart)) {
                long[] point = byDate.get(createdAt.toLocalDate());
                if (point != null) {
                    point[0]++;
                }
            }
        }

        List<HomeworkSubmission> recentSubmissions = submissionMapper.selectList(
                new LambdaQueryWrapper<HomeworkSubmission>()
                        .select(HomeworkSubmission::getSubmitTime)
                        .ge(HomeworkSubmission::getSubmitTime, trendStart));
        for (HomeworkSubmission submission : recentSubmissions) {
            LocalDateTime submitTime = submission.getSubmitTime();
            if (submitTime != null) {
                long[] point = byDate.get(submitTime.toLocalDate());
                if (point != null) {
                    point[1]++;
                }
            }
        }

        List<AdminOverviewVO.TrendPoint> trend = new ArrayList<>();
        byDate.forEach((date, counts) -> {
            AdminOverviewVO.TrendPoint point = new AdminOverviewVO.TrendPoint();
            point.setDate(date.toString());
            point.setNewUsers(counts[0]);
            point.setSubmissions(counts[1]);
            trend.add(point);
        });
        return trend;
    }

    private List<AppErrorLogVO> recentErrors() {
        try {
            List<AppErrorLog> errors = errorLogMapper.selectList(new LambdaQueryWrapper<AppErrorLog>()
                    .orderByDesc(AppErrorLog::getOccurredAt)
                    .last("LIMIT " + RECENT_ERROR_LIMIT));
            List<AppErrorLogVO> result = new ArrayList<>();
            for (AppErrorLog error : errors) {
                result.add(toErrorVo(error));
            }
            return result;
        } catch (DataAccessException e) {
            warnErrorTableUnavailable(e);
            return new ArrayList<>();
        }
    }

    private void warnErrorTableUnavailable(Exception e) {
        if (errorTableWarned.compareAndSet(false, true)) {
            log.warn("app_error_logs 不可用，请在数据库中执行 database/schema.sql 补建表：{}", e.getMessage());
        }
    }

    static AppErrorLogVO toErrorVo(AppErrorLog error) {
        AppErrorLogVO vo = new AppErrorLogVO();
        vo.setId(error.getId());
        vo.setOccurredAt(error.getOccurredAt());
        vo.setMethod(error.getMethod());
        vo.setPath(error.getPath());
        vo.setStatus(error.getStatus());
        vo.setExceptionClass(error.getExceptionClass());
        vo.setMessage(error.getMessage());
        vo.setUserId(error.getUserId());
        return vo;
    }
}
