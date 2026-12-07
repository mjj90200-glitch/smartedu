package com.smartedu.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "启用/禁用用户")
public class AdminStatusUpdateRequest {

    @NotNull(message = "状态不能为空")
    private Integer status;
}
