package com.yihanhui.topic.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HotTopicVO {
    private Long id;
    private String title;
    private String platform;
    private String platformLabel;
    private String category;
    private String categoryLabel;
    private String angle;
    private String sourceUrl;
    private LocalDate validFrom;
    private LocalDate validTo;
    private String status;
    private LocalDateTime updatedAt;
}
