package com.smartedu.agent.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartedu.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class DshRuntimeClient implements XiaozhiRuntime {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String baseUrl;

    public DshRuntimeClient(RestTemplate restTemplate, ObjectMapper objectMapper,
                            @Value("${xiaozhi.runtime-url:http://127.0.0.1:8090}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    @Override
    public String createSession(SessionSpec spec) {
        JsonNode response = post("/v1/sessions", Map.of(
                "title", spec.title(),
                "instructions", spec.instructions() == null ? "" : spec.instructions(),
                "mode", spec.mode(),
                "mcpToken", spec.mcpToken()));
        String id = response.path("sessionId").asText();
        if (id.isBlank()) {
            throw new BusinessException(500, "小智运行时未返回 sessionId");
        }
        return id;
    }

    @Override
    public void sendMessage(String runtimeSessionId, String text) {
        post("/v1/sessions/" + runtimeSessionId + "/messages", Map.of("text", text));
    }

    @Override
    public List<RuntimeEvent> events(String runtimeSessionId, long afterSeq) {
        try {
            String json = restTemplate.getForObject(
                    baseUrl + "/v1/sessions/" + runtimeSessionId + "/events?after=" + afterSeq, String.class);
            JsonNode root = objectMapper.readTree(json == null ? "{}" : json);
            List<RuntimeEvent> events = new ArrayList<>();
            for (JsonNode node : root.path("events")) {
                events.add(new RuntimeEvent(node.path("seq").asLong(),
                        node.path("type").asText(), node.path("payload").toString()));
            }
            return events;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "读取小智事件失败：" + e.getMessage());
        }
    }

    @Override
    public void cancel(String runtimeSessionId) {
        restTemplate.postForObject(baseUrl + "/v1/sessions/" + runtimeSessionId + "/cancel", null, String.class);
    }

    private JsonNode post(String path, Map<String, Object> body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        try {
            String json = restTemplate.postForObject(baseUrl + path, new HttpEntity<>(body, headers), String.class);
            return objectMapper.readTree(json == null ? "{}" : json);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "调用小智运行时失败：" + e.getMessage());
        }
    }
}
