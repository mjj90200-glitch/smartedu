package com.smartedu.agent.news;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartedu.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * SearXNG 搜索客户端（仅内网）。
 */
@Component
public class SearchClient {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String baseUrl;

    public SearchClient(RestTemplate restTemplate, ObjectMapper objectMapper,
                        @Value("${searxng.base-url:http://127.0.0.1:8888}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public record SearchResult(String title, String url, String snippet) {
    }

    public List<SearchResult> search(String query, int limit) {
        String url = UriComponentsBuilder.fromHttpUrl(baseUrl + "/search")
                .queryParam("q", query)
                .queryParam("format", "json")
                .queryParam("language", "zh-CN")
                .encode().toUriString();
        try {
            String json = restTemplate.getForObject(url, String.class);
            JsonNode root = objectMapper.readTree(json == null ? "{}" : json);
            List<SearchResult> results = new ArrayList<>();
            for (JsonNode item : root.path("results")) {
                if (results.size() >= limit) break;
                results.add(new SearchResult(item.path("title").asText(),
                        item.path("url").asText(), item.path("content").asText()));
            }
            return results;
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(SearchClient.class)
                    .warn("SearXNG 搜索失败 url={}: {}", url, e.getMessage());
            throw new BusinessException(503, "搜索服务不可用：" + e.getMessage());
        }
    }
}
