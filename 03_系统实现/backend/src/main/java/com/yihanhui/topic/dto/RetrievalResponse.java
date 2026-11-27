package com.yihanhui.topic.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetrievalResponse {
    private Long logId;
    private String mode;
    private int candidateCount;
    private int resultCount;
    private long tookMs;
    private String suggestion;
    private List<RetrievalItemVO> items;
}
