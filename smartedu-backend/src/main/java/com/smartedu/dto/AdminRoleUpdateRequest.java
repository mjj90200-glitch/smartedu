package com.smartedu.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "修改用户角色")
public class AdminRoleUpdateRequest {

    @NotBlank(message = "角色不能为空")
    private String role;
}
