package com.yihanhui.topic.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EngagementSummaryVO {
    private long complete;
    private long partial;
    private long unavailable;
    private long pending;
}
