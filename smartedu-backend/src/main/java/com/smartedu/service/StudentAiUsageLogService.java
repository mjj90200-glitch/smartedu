package com.smartedu.service;

import com.smartedu.entity.StudentAiUsageLog;
import com.smartedu.mapper.StudentAiUsageLogMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class StudentAiUsageLogService {

    private static final String DEFAULT_MODEL = "SmartEdu Agent";

    private final StudentAiUsageLogMapper studentAiUsageLogMapper;

    public StudentAiUsageLogService(StudentAiUsageLogMapper studentAiUsageLogMapper) {
        this.studentAiUsageLogMapper = studentAiUsageLogMapper;
    }

    public void recordChatUsage(Long userId, String userRole, String feature, String message, String response) {
        if (userId == null || userId <= 0 || !"STUDENT".equalsIgnoreCase(userRole)) {
            return;
        }

        StudentAiUsageLog log = new StudentAiUsageLog();
        log.setUserId(userId);
        log.setFeature(feature);
        log.setModelName(DEFAULT_MODEL);
        log.setActionSummary(buildActionSummary(message));
        log.setPromptExcerpt(shorten(message, 180));
        log.setResultExcerpt(shorten(response, 320));
        log.setCreatedAt(LocalDateTime.now());
        log.setUpdatedAt(LocalDateTime.now());
        log.setDeleted(0);
        studentAiUsageLogMapper.insert(log);
    }

    private String buildActionSummary(String message) {
        if (message == null || message.isBlank()) {
            return "学习问题咨询";
        }
        String normalized = message.trim();
        if (normalized.contains("提交作业")) {
            return "作业提交流程咨询";
        }
        if (normalized.contains("发布作业")) {
            return "作业发布咨询";
        }
        if (normalized.length() <= 18) {
            return normalized;
        }
        return normalized.substring(0, 18) + "...";
    }

    private String shorten(String text, int maxLength) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= maxLength) {
            return normalized;
        }
        return normalized.substring(0, maxLength) + "...";
    }
}
