package com.smartedu.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.common.result.PageResult;
import com.smartedu.entity.AppErrorLog;
import com.smartedu.mapper.AppErrorLogMapper;
import com.smartedu.vo.AppErrorLogVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminErrorServiceTest {

    @Mock
    private AppErrorLogMapper errorLogMapper;

    @InjectMocks
    private AdminErrorService service;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), AppErrorLog.class);
    }

    @Test
    void listDoesNotIncludeStackTrace() {
        AppErrorLog log = errorLog();
        Page<AppErrorLog> page = new Page<>(1, 20);
        page.setRecords(List.of(log));
        page.setTotal(1);
        when(errorLogMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<AppErrorLogVO> result = service.list(1, 20, null, null, null);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getList().size());
        assertNull(result.getList().get(0).getStackTrace());
        assertEquals("boom", result.getList().get(0).getMessage());
    }

    @Test
    void detailIncludesStackTrace() {
        when(errorLogMapper.selectById(9L)).thenReturn(errorLog());

        AppErrorLogVO vo = service.detail(9L);

        assertEquals(9L, vo.getId());
        assertEquals("STACKTRACE", vo.getStackTrace());
    }

    @Test
    void listDegradesToEmptyWhenTableMissing() {
        when(errorLogMapper.selectPage(any(Page.class), any()))
                .thenThrow(new org.springframework.dao.DataAccessResourceFailureException("app_error_logs missing"));

        PageResult<AppErrorLogVO> result = service.list(1, 20, null, null, null);

        assertEquals(0, result.getTotal());
        assertTrue(result.getList().isEmpty());
    }

    @Test
    void detailOfMissingLogThrows() {
        when(errorLogMapper.selectById(404L)).thenReturn(null);

        assertThrows(BusinessException.class, () -> service.detail(404L));
    }

    private static AppErrorLog errorLog() {
        AppErrorLog log = new AppErrorLog();
        log.setId(9L);
        log.setOccurredAt(LocalDateTime.now());
        log.setMethod("GET");
        log.setPath("/api/x");
        log.setStatus(500);
        log.setExceptionClass("java.lang.IllegalStateException");
        log.setMessage("boom");
        log.setStackTrace("STACKTRACE");
        log.setUserId(1L);
        return log;
    }
}
