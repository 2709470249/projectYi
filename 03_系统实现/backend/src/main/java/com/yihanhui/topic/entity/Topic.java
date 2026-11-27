package com.yihanhui.topic.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("topic")
public class Topic {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String source;
    private Long ownerUserId;
    private String title;
    private String platform;
    private String category;
    private String followerTier;
    private String scene;
    private String hook;
    private String sellingPoint;
    private LocalDate publishDate;
    private String shootPlan;
    private String memo;
    private String accountRef;
    private LocalDate collectDate;
    private String status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer deleted;
}
