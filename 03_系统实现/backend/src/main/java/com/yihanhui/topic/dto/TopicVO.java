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
public class TopicVO {
    private Long id;
    private String code;
    private String source;
    private String title;
    private String platform;
    private String platformLabel;
    private String category;
    private String categoryLabel;
    private String followerTier;
    private String followerTierLabel;
    private String scene;
    private String sceneLabel;
    private String hook;
    private String hookLabel;
    private String sellingPoint;
    private LocalDate publishDate;
    private String shootPlan;
    private String memo;
    private String status;
    private boolean mine;
    private LocalDateTime createdAt;
    /** 仅管理员可见的内部字段，商家接口返回空 */
    private String accountRef;
    /** 仅管理员可见的内部字段，商家接口返回空 */
    private LocalDate collectDate;
    private String engagementState;
    private EngagementVO engagement;
    private ScoreVO latestScore;
}
