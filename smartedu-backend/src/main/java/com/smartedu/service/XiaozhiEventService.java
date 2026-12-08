package com.smartedu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.agent.runtime.RuntimeEvent;
import com.smartedu.entity.XiaozhiEvent;
import com.smartedu.mapper.XiaozhiEventMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class XiaozhiEventService {

    private final XiaozhiEventMapper eventMapper;

    public XiaozhiEventService(XiaozhiEventMapper eventMapper) {
        this.eventMapper = eventMapper;
    }

    public void append(Long sessionId, RuntimeEvent event) {
        long exists = eventMapper.selectCount(new LambdaQueryWrapper<XiaozhiEvent>()
                .eq(XiaozhiEvent::getSessionId, sessionId)
                .eq(XiaozhiEvent::getSeq, event.seq()));
        if (exists > 0) {
            return;
        }
        XiaozhiEvent entity = new XiaozhiEvent();
        entity.setSessionId(sessionId);
        entity.setSeq(event.seq());
        entity.setType(event.type());
        entity.setPayloadJson(event.payloadJson());
        entity.setCreatedAt(LocalDateTime.now());
        eventMapper.insert(entity);
    }

    public List<XiaozhiEvent> list(Long sessionId, long afterSeq) {
        return eventMapper.selectList(new LambdaQueryWrapper<XiaozhiEvent>()
                .eq(XiaozhiEvent::getSessionId, sessionId)
                .gt(XiaozhiEvent::getSeq, afterSeq)
                .orderByAsc(XiaozhiEvent::getSeq));
    }
}
