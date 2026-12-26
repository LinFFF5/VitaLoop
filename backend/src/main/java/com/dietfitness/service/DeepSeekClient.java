package com.dietfitness.service;

import com.dietfitness.config.DeepSeekProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * DeepSeek API 客户端（OpenAI 兼容接口）
 */
@Component
public class DeepSeekClient {

    private final DeepSeekProperties properties;
    private final ObjectMapper objectMapper;

    public DeepSeekClient(DeepSeekProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    public String getModelName() {
        return properties.getModel();
    }

    public DeepSeekResult generateJsonPlan(String systemPrompt, String userPrompt) {
        long start = System.currentTimeMillis();
        if (!properties.isConfigured()) {
            return new DeepSeekResult(false, null, 0, "未配置 DEEPSEEK_API_KEY，自动切换至本地规则引擎");
        }

        String apiKey = properties.getApiKey().trim();

        try {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofSeconds(Math.max(5, properties.getTimeoutSeconds())));
            factory.setReadTimeout(Duration.ofSeconds(Math.max(5, properties.getTimeoutSeconds())));

            RestClient client = RestClient.builder()
                    .baseUrl(properties.getBaseUrl())
                    .requestFactory(factory)
                    .build();

            Map<String, Object> body = Map.of(
                    "model", properties.getModel(),
                    "temperature", 0.4,
                    "response_format", Map.of("type", "json_object"),
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userPrompt)
                    )
            );

            String responseBody = client.post()
                    .uri("/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            long latency = System.currentTimeMillis() - start;
            JsonNode root = objectMapper.readTree(responseBody);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) {
                return new DeepSeekResult(false, null, latency, "DeepSeek 返回内容为空");
            }
            return new DeepSeekResult(true, content, latency, null);
        } catch (Exception ex) {
            long latency = System.currentTimeMillis() - start;
            String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            if (!apiKey.isEmpty()) {
                msg = msg.replace(apiKey, "[REDACTED]");
            }
            msg = msg.replaceAll("(?i)Bearer\\s+\\S+", "Bearer [REDACTED]")
                    .replaceAll("sk-[A-Za-z0-9_-]+", "sk-[REDACTED]");
            if (msg.length() > 200) {
                msg = msg.substring(0, 200);
            }
            return new DeepSeekResult(false, null, latency, "DeepSeek 调用异常: " + msg);
        }
    }

    public record DeepSeekResult(boolean success, String jsonContent, long latencyMs, String errorReason) {
    }
}
