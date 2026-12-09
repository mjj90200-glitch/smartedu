package com.smartedu.agent.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartedu.agent.mcp.McpSessionContext;
import com.smartedu.agent.mcp.McpTool;
import com.smartedu.agent.news.NewsHtmlPayload;
import com.smartedu.agent.news.NewsStudioService;
import com.smartedu.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** 对话生成的新闻先存待确认（status=3）。 */
@Component
public class SavePendingNewsTool implements McpTool {

    private final NewsStudioService studioService;
    private final ObjectMapper objectMapper;

    public SavePendingNewsTool(NewsStudioService studioService, ObjectMapper objectMapper) {
        this.studioService = studioService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "news_save_pending_html";
    }

    @Override
    public String description() {
        return "保存一条待确认的 HTML 新闻，管理员预览后再发布。参数与发布工具相同；sources 必须是 [{title,url}] 对象数组。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of("type", "object", "properties", Map.of(
                "sourceUrl", Map.of("type", "string"),
                "title", Map.of("type", "string"),
                "summary", Map.of("type", "string"),
                "template", Map.of("type", "string", "enum", List.of("feature", "brief", "visual")),
                "html", Map.of("type", "string"),
                "coverUrl", Map.of("type", "string"),
                "sources", Map.of("type", "array", "minItems", 1,
                        "items", Map.of("type", "object",
                                "properties", Map.of(
                                        "title", Map.of("type", "string", "description", "来源标题"),
                                        "url", Map.of("type", "string", "description", "来源 URL")),
                                "required", List.of("title", "url"),
                                "additionalProperties", false)),
                "confidence", Map.of("type", "number")),
                "required", List.of("sourceUrl", "title", "summary", "template", "html", "sources"),
                "additionalProperties", false);
    }

    @Override
    public Object call(Map<String, Object> args, McpSessionContext ctx) {
        NewsHtmlPayload payload = objectMapper.convertValue(args, NewsHtmlPayload.class);
        try {
            Long id = studioService.savePending(payload, ctx.sessionId());
            return Map.of("newsId", id, "status", "pending_review");
        } catch (BusinessException e) {
            studioService.recordFailure(payload.sourceUrl(), payload.title(), e.getMessage(), ctx.sessionId());
            throw e;
        }
    }
}
