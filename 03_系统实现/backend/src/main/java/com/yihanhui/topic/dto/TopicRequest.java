package com.yihanhui.topic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class TopicRequest {
    @NotBlank(message = "请填写标题")
    @Size(max = 120, message = "标题不超过 120 字")
    private String title;

    @NotBlank(message = "请选择平台")
    private String platform;

    @NotBlank(message = "请选择品类")
    private String category;

    @NotBlank(message = "请选择粉丝量级")
    private String followerTier;

    @NotBlank(message = "请选择内容场景")
    private String scene;

    @NotBlank(message = "请选择钩子类型")
    private String hook;

    @NotBlank(message = "请填写核心卖点")
    @Size(max = 200, message = "核心卖点不超过 200 字")
    private String sellingPoint;

    @NotNull(message = "请选择发布时间")
    private LocalDate publishDate;

    @Size(max = 200, message = "拍摄安排不超过 200 字")
    private String shootPlan;

    @Size(max = 500, message = "备注不超过 500 字")
    private String memo;

    private String accountRef;
    private LocalDate collectDate;
}
