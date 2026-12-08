package com.smartedu.agent.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartedu.agent.mcp.McpSessionContext;
import com.smartedu.agent.mcp.McpTool;
import com.smartedu.agent.news.NewsDraftPayload;
import com.smartedu.agent.news.NewsDraftService;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class SaveNewsDraftTool implements McpTool {

    private final NewsDraftService draftService;
    private final ObjectMapper objectMapper;

    public SaveNewsDraftTool(NewsDraftService draftService, ObjectMapper objectMapper) {
        this.draftService = draftService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "news_save_draft";
    }

    @Override
    public String description() {
        return "保存一条新闻草稿。必须提供 sourceUrl、标题、摘要、至少两个内容块和一个来源；不要传 HTML。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of("type", "object", "properties", Map.of(
                "sourceUrl", Map.of("type", "string"),
                "title", Map.of("type", "string"),
                "summary", Map.of("type", "string"),
                "blocks", Map.of("type", "array"),
                "tags", Map.of("type", "array"),
                "sources", Map.of("type", "array"),
                "confidence", Map.of("type", "number")), "required",
                java.util.List.of("sourceUrl", "title", "summary", "blocks", "sources"),
                "additionalProperties", false);
    }

    @Override
    public Object call(Map<String, Object> args, McpSessionContext ctx) {
        NewsDraftPayload payload = objectMapper.convertValue(args, NewsDraftPayload.class);
        Long id = draftService.save(payload, ctx.sessionId());
        return Map.of("newsId", id, "status", "draft");
    }
}
