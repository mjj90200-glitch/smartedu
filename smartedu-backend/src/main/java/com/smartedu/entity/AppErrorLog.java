package com.smartedu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统错误日志（管理员运维台）。
 *
 * <p>只记录未处理异常，不包含请求体、参数、Header、Token。</p>
 */
@Data
@TableName("app_error_logs")
public class AppErrorLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private LocalDateTime occurredAt;

    private String method;

    private String path;

    private Integer status;

    private String exceptionClass;

    private String message;

    private String stackTrace;

    private Long userId;

    private LocalDateTime createdAt;
}
