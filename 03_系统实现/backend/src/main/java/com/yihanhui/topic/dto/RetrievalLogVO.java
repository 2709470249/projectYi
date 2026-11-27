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
public class RetrievalLogVO {
    private Long id;
    private String username;
    private String mode;
    private String platformLabel;
    private String categoryLabel;
    private String sceneLabel;
    private String hookLabel;
    private String sellingPoint;
    private String keyword;
    private int candidateCount;
    private int resultCount;
    private int tookMs;
    private LocalDateTime createdAt;
}
