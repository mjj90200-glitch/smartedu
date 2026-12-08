package com.smartedu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("news_agent_preferences")
public class NewsAgentPreference {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long adminId;

    private String topic;

    private BigDecimal weight;

    private String note;

    private LocalDateTime updatedAt;
}
