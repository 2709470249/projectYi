package com.yihanhui.topic.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

@Data
public class EngagementRequest {
    private Integer dayOffset = 7;
    private LocalDate collectedOn;
    @Min(value = 0, message = "点赞数不能为负")
    private Integer likes;
    @Min(value = 0, message = "收藏数不能为负")
    private Integer collects;
    @Min(value = 0, message = "评论数不能为负")
    private Integer comments;
    private Boolean unavailable = false;
}
