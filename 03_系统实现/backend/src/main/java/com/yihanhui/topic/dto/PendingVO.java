package com.yihanhui.topic.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PendingVO {
    private Long topicId;
    private String code;
    private String title;
    private String platformLabel;
    private String categoryLabel;
    private LocalDate publishDate;
    private long daysSincePublish;
    private String engagementState;
}
