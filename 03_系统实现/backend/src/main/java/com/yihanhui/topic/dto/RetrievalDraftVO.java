package com.yihanhui.topic.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 智能调取解析结果：只给出检索条件，排序仍由 RetrievalService 的确定性算法完成。
 */
@Data
@Builder
public class RetrievalDraftVO {
    private String mode;
    private String platform;
    private String platformLabel;
    private String category;
    private String categoryLabel;
    private String scene;
    private String sceneLabel;
    private String hook;
    private String hookLabel;
    private String sellingPoint;
    private String keyword;
    private List<String> notes;
    private String source;
    private String model;
    private long tookMs;
}
