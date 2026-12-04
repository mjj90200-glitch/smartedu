package com.smartedu.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "自动批改结果")
public class AutoGradeResultVO {

    @Schema(description = "本次批改的提交数量")
    private Integer gradedCount;

    @Schema(description = "结果提示")
    private String message;
}
