package com.yihanhui.topic.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("retrieval_log")
public class RetrievalLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String mode;
    private String platform;
    private String category;
    private String scene;
    private String hook;
    private String sellingPoint;
    private String keyword;
    private Integer candidateCount;
    private Integer resultCount;
    private Integer tookMs;
    private LocalDateTime createdAt;
}
