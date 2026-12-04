package com.smartedu.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "作业 AI 解析内容")
public class HomeworkAiAnalysisVO {

    @Schema(description = "作业 ID")
    private Long homeworkId;

    @Schema(description = "作业标题")
    private String title;

    @Schema(description = "解析状态")
    private Integer aiAnalysisStatus;

    @Schema(description = "AI 生成的解析内容")
    private String aiAnalysisContent;

    @Schema(description = "教师修改后的解析内容")
    private String teacherEditedAnalysis;
}
