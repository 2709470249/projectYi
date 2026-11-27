package com.yihanhui.topic.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScoreVO {
    private Long batchId;
    private String schemeCode;
    private String schemeVersion;
    private String groupKey;
    private String groupDesc;
    private Integer groupN;
    private Long rawE;
    private BigDecimal rankR;
    private Integer ei;
    private String state;
    private String reason;
    private LocalDateTime computedAt;
}
