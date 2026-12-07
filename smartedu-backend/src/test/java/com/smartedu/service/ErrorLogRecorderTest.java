package com.smartedu.service;

import com.smartedu.entity.AppErrorLog;
import com.smartedu.mapper.AppErrorLogMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ErrorLogRecorderTest {

    @Mock
    private AppErrorLogMapper mapper;

    @InjectMocks
    private ErrorLogRecorder recorder;

    @Test
    void recordsTruncatedMessageAndStack() {
        String longMessage = "x".repeat(2000);

        recorder.record("GET", "/api/x", 500, new RuntimeException(longMessage), 7L);

        ArgumentCaptor<AppErrorLog> captor = ArgumentCaptor.forClass(AppErrorLog.class);
        verify(mapper).insert(captor.capture());
        AppErrorLog saved = captor.getValue();
        assertEquals(1000, saved.getMessage().length());
        assertTrue(saved.getStackTrace().length() <= 8000);
        assertEquals(7L, saved.getUserId());
        assertEquals(500, saved.getStatus());
        assertEquals("GET", saved.getMethod());
        assertEquals("/api/x", saved.getPath());
        assertEquals(RuntimeException.class.getName(), saved.getExceptionClass());
    }

    @Test
    void neverThrowsWhenInsertFails() {
        when(mapper.insert(any(AppErrorLog.class))).thenThrow(new RuntimeException("db down"));

        assertDoesNotThrow(() -> recorder.record("GET", "/api/x", 500, new RuntimeException("boom"), null));
    }

    @Test
    void truncateKeepsShortText() {
        assertEquals("abc", ErrorLogRecorder.truncate("abc", 10));
        assertEquals("abcde", ErrorLogRecorder.truncate("abcdef", 5));
    }
}
