package com.smartedu.agent.tools;

import com.smartedu.agent.mcp.McpSessionContext;
import com.smartedu.agent.mcp.McpTool;
import com.smartedu.agent.news.SearchClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class SearchWebTool implements McpTool {

    private final SearchClient searchClient;

    public SearchWebTool(SearchClient searchClient) {
        this.searchClient = searchClient;
    }

    @Override
    public String name() {
        return "search_web";
    }

    @Override
    public String description() {
        return "联网搜索新闻线索，返回标题、链接和摘要。用于管理员要求找某类新闻时。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of("type", "object", "properties", Map.of(
                "query", Map.of("type", "string"),
                "limit", Map.of("type", "integer", "minimum", 1, "maximum", 10)),
                "required", List.of("query"), "additionalProperties", false);
    }

    @Override
    public Object call(Map<String, Object> args, McpSessionContext ctx) {
        int limit = args.get("limit") instanceof Number n ? Math.min(10, Math.max(1, n.intValue())) : 5;
        List<Map<String, Object>> results = searchClient.search(String.valueOf(args.get("query")), limit)
                .stream().map(r -> Map.<String, Object>of(
                        "title", r.title(), "url", r.url(), "snippet", r.snippet()))
                .toList();
        return Map.of("results", results);
    }
}
