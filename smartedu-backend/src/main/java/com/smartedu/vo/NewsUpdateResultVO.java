package com.smartedu.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "新闻抓取结果")
public class NewsUpdateResultVO {

    @Schema(description = "本次新增的新闻数量")
    private Integer savedCount;

    @Schema(description = "结果提示")
    private String message;
}
