package com.smartedu.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "点赞结果")
public class LikeResultVO {

    @Schema(description = "当前是否已点赞")
    @JsonProperty("isLiked")
    private Boolean isLiked;

    @Schema(description = "结果提示")
    private String message;
}
