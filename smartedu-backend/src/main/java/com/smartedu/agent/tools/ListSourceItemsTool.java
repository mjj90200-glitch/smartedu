package com.smartedu.agent.tools;

import com.smartedu.agent.mcp.McpSessionContext;
import com.smartedu.agent.mcp.McpTool;
import com.smartedu.agent.news.IthomeFeedClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class ListSourceItemsTool implements McpTool {

    private final IthomeFeedClient feedClient;

    public ListSourceItemsTool(IthomeFeedClient feedClient) {
        this.feedClient = feedClient;
    }

    @Override
    public String name() {
        return "news_list_source_items";
    }

    @Override
    public String description() {
        return "列出 IT之家 最新文章（标题、链接、发布时间），用于挑选今天要处理的新闻。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of("type", "object",
                "properties", Map.of("limit", Map.of("type", "integer", "minimum", 1, "maximum", 20)),
                "additionalProperties", false);
    }

    @Override
    public Object call(Map<String, Object> args, McpSessionContext ctx) {
        int limit = 10;
        Object raw = args.get("limit");
        if (raw instanceof Number number) {
            limit = Math.max(1, Math.min(20, number.intValue()));
        }
        List<Map<String, Object>> items = feedClient.list(limit).stream()
                .map(item -> Map.<String, Object>of(
                        "title", item.title(), "url", item.url(), "publishedAt", item.publishedAt()))
                .toList();
        return Map.of("items", items);
    }
}
