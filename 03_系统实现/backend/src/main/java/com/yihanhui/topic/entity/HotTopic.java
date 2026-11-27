package com.yihanhui.topic.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("hot_topic")
public class HotTopic {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    private String platform;
    private String category;
    private String angle;
    private String sourceUrl;
    private LocalDate validFrom;
    private LocalDate validTo;
    private String status;
    private Long updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
