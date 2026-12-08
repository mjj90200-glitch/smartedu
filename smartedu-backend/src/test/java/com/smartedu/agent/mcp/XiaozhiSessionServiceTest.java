package com.smartedu.agent.mcp;

import com.smartedu.agent.runtime.XiaozhiRuntime;
import com.smartedu.entity.XiaozhiSession;
import com.smartedu.mapper.XiaozhiSessionMapper;
import com.smartedu.service.XiaozhiSessionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class XiaozhiSessionServiceTest {

    private final XiaozhiSessionMapper mapper = mock(XiaozhiSessionMapper.class);
    private final XiaozhiRuntime runtime = mock(XiaozhiRuntime.class);
    private final XiaozhiSessionService service = new XiaozhiSessionService(mapper, runtime);

    @Test
    void createStoresHashNotRawTokenAndStartsRuntime() {
        when(mapper.insert(any(XiaozhiSession.class))).thenAnswer(inv -> {
            ((XiaozhiSession) inv.getArgument(0)).setId(7L);
            return 1;
        });
        when(runtime.createSession(any())).thenReturn("rt-1");

        XiaozhiSessionService.CreateSessionResult result =
                service.createSession(new XiaozhiSessionService.CreateSessionCommand("t", "manual", 1L, "sop"));

        assertNotNull(result.mcpToken());
        ArgumentCaptor<XiaozhiSession> captor = ArgumentCaptor.forClass(XiaozhiSession.class);
        verify(mapper).insert(captor.capture());
        assertEquals(7L, result.sessionId());
        assertEquals(64, captor.getValue().getMcpTokenHash().length());
        assertEquals("manual", captor.getValue().getMode());
        assertEquals("rt-1", captor.getValue().getRuntimeSessionId());
    }

    @Test
    void resolveReturnsNullForUnknownToken() {
        when(mapper.selectOne(any())).thenReturn(null);
        assertNull(service.resolve("bad-token"));
    }
}
