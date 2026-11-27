package com.yihanhui.topic.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("retrieval_hit")
public class RetrievalHit {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long logId;
    private Long topicId;
    private Integer rankNo;
    private BigDecimal similarity;
    private String matchedFields;
    private String reason;
}
