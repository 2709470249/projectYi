package com.yihanhui.topic.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EngagementSaveResponse {
    private EngagementVO engagement;
    private ScoreVO score;
    private String reason;
}
