package com.smartedu.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "学习提醒结果")
public class RemindResultVO {

    @Schema(description = "课程 ID")
    private Long courseId;

    @Schema(description = "被提醒的学生数量")
    private Integer remindedCount;

    @Schema(description = "被提醒的学生姓名")
    private List<String> studentNames;

    @Schema(description = "结果提示")
    private String message;
}
