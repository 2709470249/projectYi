package com.yihanhui.topic.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetrievalItemVO {
    private int rank;
    private Long topicId;
    private String code;
    private String title;
    private String platform;
    private String platformLabel;
    private String category;
    private String categoryLabel;
    private String followerTierLabel;
    private String sceneLabel;
    private String hookLabel;
    private String sellingPoint;
    private LocalDate publishDate;
    private BigDecimal similarity;
    private List<String> matchedFields;
    private String reason;
    private ScoreVO score;
}
