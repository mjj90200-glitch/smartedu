package com.smartedu.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 管理员运维台概览。口径见设计文档 §5.5。
 */
@Data
@Schema(description = "运维台概览")
public class AdminOverviewVO {

    private UserStats userStats;

    private HomeworkStats homeworkStats;

    private VideoStats videoStats;

    private NewsStats newsStats;

    private List<TrendPoint> trend;

    private List<AppErrorLogVO> recentErrors;

    @Data
    @Schema(description = "用户统计")
    public static class UserStats {
        private long total;
        private long enabledCount;
        private long disabledCount;
        private long studentCount;
        private long teacherCount;
        private long adminCount;
        private long newToday;
    }

    @Data
    @Schema(description = "作业统计")
    public static class HomeworkStats {
        private long total;
        /** status IN (1,2,3)：非草稿 */
        private long published;
        /** 待批改提交数 */
        private long pendingGrading;
    }

    @Data
    @Schema(description = "视频统计")
    public static class VideoStats {
        private long pending;
        private long approved;
    }

    @Data
    @Schema(description = "新闻统计")
    public static class NewsStats {
        private long total;
        /** 今日入库 */
        private long today;
    }

    @Data
    @Schema(description = "趋势点")
    public static class TrendPoint {
        private String date;
        private long newUsers;
        private long submissions;
    }
}
