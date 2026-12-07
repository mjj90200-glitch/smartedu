package com.smartedu.common.exception;

import com.smartedu.service.ErrorLogRecorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 未处理异常：HTTP 500 + 落库；业务异常不落库。
 */
class UnhandledExceptionCaptureTest {

    private ErrorLogRecorder recorder;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        recorder = mock(ErrorLogRecorder.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new BoomController())
                .setControllerAdvice(new GlobalExceptionHandler(recorder))
                .build();
    }

    @Test
    void unhandledExceptionReturns500AndRecords() throws Exception {
        mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500));

        verify(recorder).record(any(LocalDateTime.class), eq("GET"), contains("/test/boom"), eq(500),
                eq(IllegalStateException.class.getName()), anyString(), anyString(), isNull());
    }

    @Test
    void businessExceptionIsNotRecorded() throws Exception {
        mockMvc.perform(get("/test/business"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));

        verify(recorder, never()).record(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void accessDeniedReturns403() throws Exception {
        mockMvc.perform(get("/test/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @RestController
    static class BoomController {

        @GetMapping("/test/boom")
        public void boom() {
            throw new IllegalStateException("boom");
        }

        @GetMapping("/test/forbidden")
        public void forbidden() {
            throw new AccessDeniedException("no");
        }

        @GetMapping("/test/business")
        public void business() {
            throw new BusinessException(400, "业务失败");
        }
    }
}
