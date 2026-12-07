package com.smartedu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 小智会话：一次任务/对话的元数据。
 */
@Data
@TableName("xiaozhi_sessions")
public class XiaozhiSession implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String title;

    private String runtimeSessionId;

    /** manual / scheduled */
    private String mode;

    private Long actorId;

    /** 只存 SHA-256，不存原文 */
    private String mcpTokenHash;

    /** CREATED / RUNNING / IDLE / FAILED */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime startedAt;

    private LocalDateTime endedAt;

    private String errorMessage;
}
