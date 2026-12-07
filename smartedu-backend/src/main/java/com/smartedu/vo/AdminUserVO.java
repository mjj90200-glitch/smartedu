package com.smartedu.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端用户视图。不包含 password 字段。
 */
@Data
@Schema(description = "管理端用户")
public class AdminUserVO {

    private Long id;

    private String username;

    private String realName;

    private String email;

    private String phone;

    private String role;

    private String grade;

    private String major;

    private String className;

    private String department;

    private String title;

    private Integer status;

    private LocalDateTime lastLoginTime;

    private LocalDateTime createdAt;
}
