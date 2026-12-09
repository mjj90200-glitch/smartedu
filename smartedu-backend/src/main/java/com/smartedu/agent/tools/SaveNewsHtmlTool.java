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

/** 直接发布 HTML 新闻（智能抓取使用）。 */
@Component
public class SaveNewsHtmlTool implements McpTool {

    private final NewsStudioService studioService;
    private final ObjectMapper objectMapper;

    public SaveNewsHtmlTool(NewsStudioService studioService, ObjectMapper objectMapper) {
        this.studioService = studioService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "news_save_published_html";
    }

    @Override
    public String description() {
        return "保存并直接发布一条 HTML 新闻。HTML 必须使用 feature/brief/visual 三套模板之一，图片必须是本地路径。sources 必须是 [{title,url}] 对象数组，不能是字符串数组。";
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
            Long id = studioService.publish(payload, ctx.sessionId());
            return Map.of("newsId", id, "status", "published");
        } catch (BusinessException e) {
            studioService.recordFailure(payload.sourceUrl(), payload.title(), e.getMessage(), ctx.sessionId());
            throw e;
        }
    }
}
