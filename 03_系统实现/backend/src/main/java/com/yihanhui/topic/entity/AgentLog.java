package com.yihanhui.topic.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 智能解析调用记录，用于答辩时说明 Agent 的输入输出可追溯。
 * 只记录解析过程，不记录最终是否入库（入库走 operation_log）。
 */
@Data
@TableName("agent_log")
public class AgentLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String username;
    /** DRAFT_TOPIC / PARSE_RETRIEVAL */
    private String scene;
    /** MODEL / RULE */
    private String source;
    private String model;
    private Integer inputChars;
    private String inputSummary;
    private String outputJson;
    private Integer tookMs;
    private Integer success;
    private String errorMessage;
    private LocalDateTime createdAt;
}
