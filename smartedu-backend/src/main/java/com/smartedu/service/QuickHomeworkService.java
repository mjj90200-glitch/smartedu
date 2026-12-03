package com.smartedu.service;

import com.smartedu.entity.Homework;
import com.smartedu.mapper.HomeworkMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 快速作业服务
 * 简化的作业流程：上传文档 → 直接发布
 * @author SmartEdu Team
 */
@Service
public class QuickHomeworkService {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(QuickHomeworkService.class);

    private final HomeworkMapper homeworkMapper;
    private final HomeworkAnalysisService homeworkAnalysisService;

    @Value("${file.upload-dir:uploads}")
    private String uploadDir;

    public QuickHomeworkService(HomeworkMapper homeworkMapper,
                                HomeworkAnalysisService homeworkAnalysisService) {
        this.homeworkMapper = homeworkMapper;
        this.homeworkAnalysisService = homeworkAnalysisService;
    }

    /**
     * 快速发布作业（一步完成：上传文档 + 创建 + 发布）
     */
    @Transactional
    public Map<String, Object> quickPublish(MultipartFile file, String title, Long courseId,
                                             String description, String startTime, String endTime,
                                             Long teacherId) throws IOException {
        // 保存文件
        String attachmentUrl = saveFile(file, "homework");
        String attachmentName = file.getOriginalFilename();

        // 创建作业
        Homework homework = new Homework();
        homework.setTitle(title);
        homework.setDescription(description != null ? description : "");
        homework.setCourseId(courseId);
        homework.setTeacherId(teacherId);
        homework.setQuestionIds(""); // 快速作业模式不需要题目ID
        homework.setAttachmentUrl(attachmentUrl);
        homework.setAttachmentName(attachmentName);
        homework.setTotalScore(new BigDecimal("100"));
        homework.setPassScore(new BigDecimal("60"));

        // 设置时间
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        if (startTime != null && !startTime.isEmpty()) {
            homework.setStartTime(LocalDateTime.parse(startTime, formatter));
        } else {
            homework.setStartTime(LocalDateTime.now());
        }
        if (endTime != null && !endTime.isEmpty()) {
            homework.setEndTime(LocalDateTime.parse(endTime, formatter));
        } else {
            homework.setEndTime(LocalDateTime.now().plusDays(7));
        }

        homework.setSubmitLimit(0);
        homework.setTimeLimitMinutes(0);
        homework.setAutoGrade(0);
        homework.setStatus(1); // 直接发布

        homeworkMapper.insert(homework);

        // ========== 触发 AI 解析生成 ==========
        Long homeworkId = homework.getId();
        logger.info("======== 作业发布成功，开始触发 AI 解析 ========");
        logger.info("作业ID: {}, 标题: {}", homeworkId, homework.getTitle());
        logger.info("附件URL: {}", homework.getAttachmentUrl());

        try {
            homeworkAnalysisService.generateAnalysisAsync(homeworkId);
            logger.info("======== AI 解析异步任务已触发 ========");
        } catch (Exception e) {
            // AI 解析失败不影响作业发布，仅记录日志
            logger.error("======== 触发 AI 解析失败：{} ========", e.getMessage(), e);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("id", homework.getId());
        result.put("title", homework.getTitle());
        result.put("attachmentUrl", homework.getAttachmentUrl());
        result.put("attachmentName", homework.getAttachmentName());
        result.put("message", "作业发布成功");

        return result;
    }

    /**
     * 保存文件
     */
    private String saveFile(MultipartFile file, String type) throws IOException {
        // 获取项目根目录的绝对路径
        String projectDir = System.getProperty("user.dir");

        // 创建上传目录
        String datePath = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        Path dirPath = Paths.get(projectDir, uploadDir, type, datePath);

        // 确保目录存在
        Files.createDirectories(dirPath);

        // 生成文件名
        String originalFilename = file.getOriginalFilename();
        String extension = originalFilename != null && originalFilename.contains(".")
            ? originalFilename.substring(originalFilename.lastIndexOf("."))
            : "";
        String newFilename = UUID.randomUUID().toString() + extension;

        // 保存文件
        Path filePath = dirPath.resolve(newFilename);
        file.transferTo(filePath.toAbsolutePath().toFile());

        // 返回相对路径（用于URL访问）
        return "/uploads/" + type + "/" + datePath + "/" + newFilename;
    }
}
