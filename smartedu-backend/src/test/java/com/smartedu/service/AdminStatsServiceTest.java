package com.smartedu.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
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
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminStatsServiceTest {

    @Mock private UserMapper userMapper;
    @Mock private HomeworkMapper homeworkMapper;
    @Mock private HomeworkSubmissionMapper submissionMapper;
    @Mock private VideoPostMapper videoMapper;
    @Mock private NewsMapper newsMapper;
    @Mock private AppErrorLogMapper errorLogMapper;

    @InjectMocks private AdminStatsService service;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> entity : List.of(User.class, Homework.class, HomeworkSubmission.class,
                VideoPost.class, News.class, AppErrorLog.class)) {
            TableInfoHelper.initTableInfo(assistant, entity);
        }
    }

    @Test
    void aggregatesOverviewWithFixedSemantics() {
        LocalDateTime now = LocalDateTime.now();
        stubCommonStats();

        when(userMapper.selectList(any(Wrapper.class))).thenReturn(List.of(
                user(now), user(now), user(now.minusDays(1))));

        AppErrorLog error = new AppErrorLog();
        error.setId(9L);
        error.setOccurredAt(now);
        error.setMessage("boom");
        when(errorLogMapper.selectList(any(Wrapper.class))).thenReturn(List.of(error));

        AdminOverviewVO vo = service.getOverview();

        assertEquals(10, vo.getUserStats().getTotal());
        assertEquals(8, vo.getUserStats().getEnabledCount());
        assertEquals(2, vo.getUserStats().getDisabledCount());
        assertEquals(6, vo.getUserStats().getStudentCount());
        assertEquals(3, vo.getUserStats().getTeacherCount());
        assertEquals(1, vo.getUserStats().getAdminCount());
        assertEquals(2, vo.getUserStats().getNewToday());

        assertEquals(5, vo.getHomeworkStats().getTotal());
        assertEquals(3, vo.getHomeworkStats().getPublished());
        assertEquals(1, vo.getHomeworkStats().getPendingGrading());

        assertEquals(2, vo.getVideoStats().getPending());
        assertEquals(7, vo.getVideoStats().getApproved());

        assertEquals(100, vo.getNewsStats().getTotal());
        assertEquals(5, vo.getNewsStats().getToday());

        assertEquals(7, vo.getTrend().size());
        AdminOverviewVO.TrendPoint last = vo.getTrend().get(6);
        assertEquals(2, last.getNewUsers());
        assertEquals(1, last.getSubmissions());

        assertEquals(1, vo.getRecentErrors().size());
        assertEquals(9L, vo.getRecentErrors().get(0).getId());
    }

    @Test
    void overviewSurvivesMissingErrorTable() {
        stubCommonStats();
        when(userMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(errorLogMapper.selectList(any(Wrapper.class)))
                .thenThrow(new DataAccessResourceFailureException("app_error_logs missing"));

        AdminOverviewVO vo = service.getOverview();

        assertEquals(10, vo.getUserStats().getTotal());
        assertTrue(vo.getRecentErrors().isEmpty());
    }

    private void stubCommonStats() {
        when(userMapper.selectCount(isNull())).thenReturn(10L);
        // enabled, disabled, student, teacher, admin, newToday
        when(userMapper.selectCount(any(Wrapper.class))).thenReturn(8L, 2L, 6L, 3L, 1L, 2L);

        when(homeworkMapper.selectCount(isNull())).thenReturn(5L);
        when(homeworkMapper.selectCount(any(Wrapper.class))).thenReturn(3L);

        when(submissionMapper.selectCount(any(Wrapper.class))).thenReturn(1L);
        when(submissionMapper.selectList(any(Wrapper.class))).thenReturn(List.of(
                submission(LocalDateTime.now()), submission(LocalDateTime.now().minusDays(1))));

        when(videoMapper.selectCount(any(Wrapper.class))).thenReturn(2L, 7L);
        when(newsMapper.selectCount(isNull())).thenReturn(100L);
        when(newsMapper.selectCount(any(Wrapper.class))).thenReturn(5L);
    }

    private static User user(LocalDateTime createdAt) {
        User u = new User();
        u.setCreatedAt(createdAt);
        return u;
    }

    private static HomeworkSubmission submission(LocalDateTime submitTime) {
        HomeworkSubmission s = new HomeworkSubmission();
        s.setSubmitTime(submitTime);
        return s;
    }
}
