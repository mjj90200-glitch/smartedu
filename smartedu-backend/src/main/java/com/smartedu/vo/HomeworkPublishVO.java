package com.smartedu.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "文档发布作业结果")
public class HomeworkPublishVO {

    @Schema(description = "作业 ID")
    private Long id;

    @Schema(description = "作业标题")
    private String title;

    @Schema(description = "附件访问路径")
    private String attachmentUrl;

    @Schema(description = "附件原始文件名")
    private String attachmentName;

    @Schema(description = "结果提示")
    private String message;
}
