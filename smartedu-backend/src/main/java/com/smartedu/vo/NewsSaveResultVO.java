package com.smartedu.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "新闻保存结果")
public class NewsSaveResultVO {

    @Schema(description = "新增新闻的 ID（更新时为空）")
    private Long id;
}
