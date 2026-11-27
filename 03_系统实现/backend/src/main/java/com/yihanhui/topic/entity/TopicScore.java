package com.yihanhui.topic.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("topic_score")
public class TopicScore {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long batchId;
    private Long topicId;
    private String groupKey;
    private String groupDesc;
    private Integer groupN;
    private Long rawE;
    private BigDecimal rankR;
    private Integer ei;
    private String state;
    private String missingFields;
    private LocalDateTime createdAt;
}
