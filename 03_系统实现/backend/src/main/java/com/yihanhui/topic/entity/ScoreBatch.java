package com.yihanhui.topic.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("score_batch")
public class ScoreBatch {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String schemeCode;
    private String schemeVersion;
    private Integer thresholdN;
    private String triggerType;
    private Long operatorId;
    private String note;
    private LocalDateTime computedAt;
}
