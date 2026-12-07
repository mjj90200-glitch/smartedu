package com.smartedu.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统错误日志响应。列表不返回 stackTrace，详情才返回。
 */
@Data
@Schema(description = "系统错误日志")
public class AppErrorLogVO {

    private Long id;

    private LocalDateTime occurredAt;

    private String method;

    private String path;

    private Integer status;

    private String exceptionClass;

    private String message;

    private Long userId;

    private String stackTrace;
}
