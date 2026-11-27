package com.yihanhui.topic.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 智能登记解析结果。所有编码字段都是词表里的真实编码，未识别为 null。
 * 这里只生成草稿，写库仍走原登记接口，由用户确认。
 */
@Data
@Builder
public class TopicDraftVO {
    private String title;
    private String sellingPoint;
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
    private LocalDate publishDate;
    private String publishDateText;
    private List<String> notes;
    /** MODEL 表示本地模型解析，RULE 表示规则降级解析 */
    private String source;
    private String model;
    private long tookMs;
}
