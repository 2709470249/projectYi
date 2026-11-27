package com.yihanhui.topic.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AgentStatusVO {
    private boolean enabled;
    private boolean reachable;
    private String model;
    private String message;
}
