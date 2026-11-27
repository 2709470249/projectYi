package com.yihanhui.topic.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RetrievalRequest {
    @NotBlank(message = "请选择调取路径")
    private String mode;
    private String platform;
    private String category;
    private String scene;
    private String hook;
    private String sellingPoint;
    private String keyword;
    private Long excludeTopicId;
    private Integer limit = 10;
}
