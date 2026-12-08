package com.smartedu.vo;

import com.smartedu.entity.XiaozhiSession;

import java.time.LocalDateTime;

public record XiaozhiSessionVO(Long id, String title, String mode, String status,
                               LocalDateTime createdAt, LocalDateTime startedAt,
                               LocalDateTime endedAt, String errorMessage) {

    public static XiaozhiSessionVO from(XiaozhiSession session) {
        return new XiaozhiSessionVO(session.getId(), session.getTitle(), session.getMode(),
                session.getStatus(), session.getCreatedAt(), session.getStartedAt(),
                session.getEndedAt(), session.getErrorMessage());
    }
}
