package com.smartedu.service;

import com.smartedu.entity.Homework;
import com.smartedu.mapper.CourseMapper;
import com.smartedu.mapper.HomeworkMapper;
import com.smartedu.mapper.HomeworkSubmissionMapper;
import com.smartedu.mapper.UserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文档式发布作业（原 QuickHomework 流程）的回归测试。
 * 不依赖 Spring 上下文和数据库。
 */
class HomeworkServicePublishTest {

    private static final Path UPLOAD_ROOT = Path.of("target", "test-uploads");

    private HomeworkMapper homeworkMapper;
    private HomeworkAnalysisService homeworkAnalysisService;
    private HomeworkService homeworkService;

    @BeforeEach
    void setUp() {
        homeworkMapper = mock(HomeworkMapper.class);
        homeworkAnalysisService = mock(HomeworkAnalysisService.class);

        homeworkService = new HomeworkService(
                mock(HomeworkSubmissionMapper.class),
                mock(CourseMapper.class),
                mock(UserMapper.class),
                mock(AIGradeService.class),
                homeworkAnalysisService,
                mock(StudentLearningAnalysisService.class)
        );
        ReflectionTestUtils.setField(homeworkService, "baseMapper", homeworkMapper);
        ReflectionTestUtils.setField(homeworkService, "uploadDir", UPLOAD_ROOT.toString());

        when(homeworkMapper.insert(any(Homework.class))).thenAnswer(invocation -> {
            Homework homework = invocation.getArgument(0);
            homework.setId(42L);
            return 1;
        });
    }

    @AfterEach
    void cleanUp() throws Exception {
        if (Files.exists(UPLOAD_ROOT)) {
            try (var paths = Files.walk(UPLOAD_ROOT)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (Exception ignored) {
                        // 清理失败不影响断言
                    }
                });
            }
        }
    }

    @Test
    void publishesHomeworkAndTriggersAnalysis() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "homework.txt", "text/plain", "第一题：简述二叉树".getBytes(StandardCharsets.UTF_8));

        Map<String, Object> result = homeworkService.publishWithDocument(
                file, "第一次作业", 3L, "描述", null, null, 9L);

        assertEquals(42L, result.get("id"));
        assertEquals("第一次作业", result.get("title"));
        assertEquals("homework.txt", result.get("attachmentName"));
        String attachmentUrl = (String) result.get("attachmentUrl");
        assertNotNull(attachmentUrl);
        assertTrue(attachmentUrl.startsWith("/uploads/homework/"));

        ArgumentCaptor<Homework> captor = ArgumentCaptor.forClass(Homework.class);
        verify(homeworkMapper).insert(captor.capture());
        Homework saved = captor.getValue();
        assertEquals(9L, saved.getTeacherId());
        assertEquals(3L, saved.getCourseId());
        assertEquals(1, saved.getStatus());
        assertEquals("", saved.getQuestionIds());
        assertEquals(0, new BigDecimal("100").compareTo(saved.getTotalScore()));
        assertNotNull(saved.getStartTime());
        assertNotNull(saved.getEndTime());

        Path savedFile = UPLOAD_ROOT.resolve(attachmentUrl.substring("/uploads/".length()));
        assertTrue(Files.exists(savedFile), "上传文件应落盘");

        verify(homeworkAnalysisService).generateAnalysisAsync(42L);
    }

    @Test
    void analysisFailureDoesNotBreakPublish() throws Exception {
        doThrow(new RuntimeException("AI 不可用")).when(homeworkAnalysisService).generateAnalysisAsync(42L);
        MockMultipartFile file = new MockMultipartFile(
                "file", "homework.txt", "text/plain", "题目".getBytes(StandardCharsets.UTF_8));

        Map<String, Object> result = homeworkService.publishWithDocument(
                file, "AI 异常时的作业", 3L, null, null, null, 9L);

        assertEquals(42L, result.get("id"));
        verify(homeworkMapper).insert(any(Homework.class));
    }
}
