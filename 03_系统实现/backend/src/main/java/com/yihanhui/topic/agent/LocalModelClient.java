package com.yihanhui.topic.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 本地模型客户端：直接调用 Ollama 的 /api/chat。
 * 只使用 Spring 自带 HTTP 客户端，不引入额外 SDK。
 */
@Slf4j
@Component
public class LocalModelClient {
    private final AgentProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    /** 当前 Ollama 版本是否支持 think 参数，null 表示尚未验证 */
    private volatile Boolean thinkSupported = null;

    public LocalModelClient(AgentProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(properties.getTimeoutMs());
        this.restClient = RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(factory)
                .build();
    }

    public boolean isEnabled() {
        return properties.isEnabled();
    }

    public String modelName() {
        return properties.getModel();
    }

    /** 探活：服务可达且配置的模型已安装 */
    public boolean reachable() {
        if (!properties.isEnabled()) {
            return false;
        }
        try {
            String body = restClient.get().uri("/api/tags").retrieve().body(String.class);
            JsonNode root = objectMapper.readTree(body);
            for (JsonNode model : root.path("models")) {
                if (properties.getModel().equals(model.path("name").asText())) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            log.debug("本地模型探活失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 请求模型输出一个 JSON 对象。
     * 固定关闭思考模式：开启时实测耗时从 2 秒涨到 37 秒，且对抽取质量没有帮助。
     */
    public String chatJson(String systemPrompt, String userPrompt) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", properties.getModel());
        payload.put("stream", false);
        payload.put("format", "json");
        payload.put("options", Map.of("temperature", 0, "num_predict", 450));
        payload.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)));
        if (!Boolean.FALSE.equals(thinkSupported)) {
            payload.put("think", false);
        }

        String response;
        try {
            response = post(payload);
        } catch (RestClientResponseException e) {
            // 老版本 Ollama 不认识 think 参数，去掉后重试一次
            if (!Boolean.FALSE.equals(thinkSupported) && e.getStatusCode().value() == 400) {
                payload.remove("think");
                thinkSupported = false;
                response = post(payload);
            } else {
                throw new AgentUnavailableException("本地模型调用失败：" + e.getStatusText());
            }
        } catch (Exception e) {
            throw new AgentUnavailableException("本地模型不可用：" + e.getMessage());
        }
        if (thinkSupported == null) {
            thinkSupported = true;
        }
        try {
            JsonNode root = objectMapper.readTree(response);
            return root.path("message").path("content").asText("");
        } catch (Exception e) {
            throw new AgentUnavailableException("模型返回内容无法解析");
        }
    }

    private String post(Map<String, Object> payload) {
        return restClient.post()
                .uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);
    }

    static class AgentUnavailableException extends RuntimeException {
        AgentUnavailableException(String message) {
            super(message);
        }
    }
}
