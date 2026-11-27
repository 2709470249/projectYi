package com.yihanhui.topic.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("engagement")
public class Engagement {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long topicId;
    private Integer dayOffset;
    private LocalDate collectedOn;
    private Integer likes;
    private Integer collects;
    private Integer comments;
    private String state;
    private String missingFields;
    private Long recordedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
