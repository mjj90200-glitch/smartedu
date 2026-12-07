package com.smartedu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.entity.AppErrorLog;
import com.smartedu.mapper.AppErrorLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalDateTime;

/**
 * 系统错误日志记录器。
 *
 * <p>未处理异常由 {@code GlobalExceptionHandler} 在请求线程上提取时间、消息与堆栈，
 * 再异步落库；写入失败只记录 warn，绝不影响原始响应。</p>
 */
@Component
public class ErrorLogRecorder {

    private static final Logger log = LoggerFactory.getLogger(ErrorLogRecorder.class);

    private static final int METHOD_MAX = 10;
    private static final int PATH_MAX = 500;
    private static final int CLASS_MAX = 255;
    private static final int MESSAGE_MAX = 1000;
    private static final int STACK_MAX = 8000;
    private static final int RETENTION_DAYS = 30;

    private final AppErrorLogMapper mapper;

    public ErrorLogRecorder(AppErrorLogMapper mapper) {
        this.mapper = mapper;
    }

    @Async("errorLogExecutor")
    public void record(LocalDateTime occurredAt,
                       String method,
                       String path,
                       Integer status,
                       String exceptionClass,
                       String message,
                       String stackTrace,
                       Long userId) {
        try {
            AppErrorLog entry = new AppErrorLog();
            entry.setOccurredAt(occurredAt != null ? occurredAt : LocalDateTime.now());
            entry.setCreatedAt(LocalDateTime.now());
            entry.setMethod(truncate(method, METHOD_MAX));
            entry.setPath(truncate(path, PATH_MAX));
            entry.setStatus(status);
            entry.setExceptionClass(truncate(exceptionClass, CLASS_MAX));
            entry.setMessage(truncate(message, MESSAGE_MAX));
            entry.setStackTrace(truncate(stackTrace, STACK_MAX));
            entry.setUserId(userId);
            mapper.insert(entry);
        } catch (Exception e) {
            log.warn("记录系统错误日志失败：{}", e.getMessage());
        }
    }

    /**
     * 每天 03:30 清理 30 天前的错误日志，避免无限增长。
     */
    @Scheduled(cron = "0 30 3 * * ?")
    public void purgeOldLogs() {
        try {
            int deleted = mapper.delete(new LambdaQueryWrapper<AppErrorLog>()
                    .lt(AppErrorLog::getOccurredAt, LocalDateTime.now().minusDays(RETENTION_DAYS)));
            if (deleted > 0) {
                log.info("已清理系统错误日志 {} 条", deleted);
            }
        } catch (Exception e) {
            log.warn("清理系统错误日志失败：{}", e.getMessage());
        }
    }

    static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    /**
     * 在请求线程上提取堆栈，避免异步任务持有 Throwable 引用。
     */
    public static String stackTraceOf(Throwable error) {
        if (error == null) {
            return null;
        }
        StringWriter writer = new StringWriter();
        error.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }
}
