package com.yihanhui.topic.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummaryVO {
    private long topicTotal;
    private long activeTotal;
    private long sampleTotal;
    private long returnedComplete;
    private long returnedPartial;
    private long pendingReturn;
    private long undetermined;
    private LocalDateTime lastBatchAt;
}
