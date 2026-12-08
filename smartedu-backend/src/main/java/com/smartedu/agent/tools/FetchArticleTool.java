package com.smartedu.agent.tools;

import com.smartedu.agent.http.SafeHttpClient;
import com.smartedu.agent.mcp.McpSessionContext;
import com.smartedu.agent.mcp.McpTool;
import com.smartedu.agent.news.ArticleExtractor;
import com.smartedu.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class FetchArticleTool implements McpTool {

    private final SafeHttpClient httpClient;
    private final ArticleExtractor extractor;

    public FetchArticleTool(SafeHttpClient httpClient, ArticleExtractor extractor) {
        this.httpClient = httpClient;
        this.extractor = extractor;
    }

    @Override
    public String name() {
        return "news_fetch_article";
    }

    @Override
    public String description() {
        return "抓取一篇文章的标题、正文、封面图和图片列表。只允许白名单域名。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of("type", "object",
                "properties", Map.of("url", Map.of("type", "string")),
                "required", java.util.List.of("url"),
                "additionalProperties", false);
    }

    @Override
    public Object call(Map<String, Object> args, McpSessionContext ctx) {
        Object raw = args.get("url");
        if (!(raw instanceof String url) || url.isBlank()) {
            throw new BusinessException(400, "url 不能为空");
        }
        String html = httpClient.getPublic(url);
        ArticleExtractor.ExtractedArticle article = extractor.extract(html, url);
        return Map.of(
                "title", article.title(),
                "text", article.text(),
                "ogImage", article.ogImage() == null ? "" : article.ogImage(),
                "images", article.images(),
                "publishedAt", article.publishedAt() == null ? "" : article.publishedAt());
    }
}
