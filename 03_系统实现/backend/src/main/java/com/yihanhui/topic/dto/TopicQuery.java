package com.yihanhui.topic.dto;

import lombok.Data;

@Data
public class TopicQuery {
    private String keyword;
    private String platform;
    private String category;
    private String followerTier;
    private String scene;
    private String hook;
    private String source;
    private String status;
    private Integer page = 1;
    private Integer size = 20;
    private String sort;
    private Boolean mine;
}
