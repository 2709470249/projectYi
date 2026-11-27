package com.yihanhui.topic.agent;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 本地大模型（Ollama）接入配置。关闭后不影响手填与检索，只是没有智能解析。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.agent")
public class AgentProperties {
    /** 是否启用智能解析 */
    private boolean enabled = true;
    /** Ollama 地址 */
    private String baseUrl = "http://127.0.0.1:11434";
    /** 使用的本地模型名 */
    private String model = "qwen3:4b";
    /** 单次推理超时（毫秒） */
    private int timeoutMs = 20000;
    /** 单次输入长度上限 */
    private int maxInputChars = 1000;
    /** 每个用户每分钟调用次数上限 */
    private int maxCallsPerMinute = 10;
}
