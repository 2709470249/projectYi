package com.yihanhui.topic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class HotTopicRequest {
    @NotBlank(message = "请填写参考方向标题")
    @Size(max = 120, message = "标题不超过 120 字")
    private String title;
    private String platform;
    private String category;
    @Size(max = 200, message = "参考角度不超过 200 字")
    private String angle;
    @Size(max = 300, message = "参考链接不超过 300 字")
    private String sourceUrl;
    private LocalDate validFrom;
    private LocalDate validTo;
    private String status = "ENABLED";
}
