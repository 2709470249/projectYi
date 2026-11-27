package com.yihanhui.topic.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EngagementVO {
    private LocalDate collectedOn;
    private Integer likes;
    private Integer collects;
    private Integer comments;
    private String state;
    private List<String> missingFields;
}
