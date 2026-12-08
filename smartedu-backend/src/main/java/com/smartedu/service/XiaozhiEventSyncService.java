package com.smartedu.service;

import com.smartedu.agent.runtime.RuntimeEvent;
import com.smartedu.agent.runtime.XiaozhiRuntime;
import com.smartedu.entity.XiaozhiEvent;
import com.smartedu.entity.XiaozhiSession;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 把 sidecar 内存中的事件同步到数据库；管理端轮询时触发。
 */
@Service
public class XiaozhiEventSyncService {

    private final XiaozhiSessionService sessionService;
    private final XiaozhiEventService eventService;
    private final XiaozhiRuntime runtime;

    public XiaozhiEventSyncService(XiaozhiSessionService sessionService,
                                   XiaozhiEventService eventService,
                                   XiaozhiRuntime runtime) {
        this.sessionService = sessionService;
        this.eventService = eventService;
        this.runtime = runtime;
    }

    public void sync(Long sessionId) {
        XiaozhiSession session = sessionService.getById(sessionId);
        if (session.getRuntimeSessionId() == null) {
            return;
        }
        List<XiaozhiEvent> existing = eventService.list(sessionId, 0);
        long last = existing.stream().mapToLong(XiaozhiEvent::getSeq).max().orElse(0);
        for (RuntimeEvent event : runtime.events(session.getRuntimeSessionId(), last)) {
            eventService.append(sessionId, event);
        }
    }
}
