package com.smartedu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 小智会话事件：只追加，按 (session_id, seq) 唯一。
 */
@Data
@TableName("xiaozhi_events")
public class XiaozhiEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private Long seq;

    private String type;

    private String payloadJson;

    private LocalDateTime createdAt;
}
