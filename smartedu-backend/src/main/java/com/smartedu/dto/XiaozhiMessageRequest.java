package com.smartedu.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class XiaozhiMessageRequest {

    @NotBlank(message = "消息不能为空")
    private String text;
}
