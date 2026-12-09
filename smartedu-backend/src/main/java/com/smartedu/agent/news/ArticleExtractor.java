package com.smartedu.agent.news;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 从文章 HTML 中提取标题、正文、封面图与图片列表。
 */
@Component
public class ArticleExtractor {

    public record ExtractedArticle(String title, String text, String html,
                                   String ogImage, List<String> images, String publishedAt) {
    }

    public ExtractedArticle extract(String html, String baseUrl) {
        Document doc = Jsoup.parse(html, baseUrl);
        String title = firstText(doc, "h1");
        if (title.isBlank()) {
            title = firstText(doc, "meta[property=og:title]");
        }
        if (title.isBlank()) {
            title = doc.title();
        }

        Element container = doc.selectFirst(".post_content, #paragraph, article, .content");
        if (container == null) {
            container = doc.body();
        }
        String text = container == null ? "" : container.text();
        String contentHtml = container == null ? "" : container.html();

        String ogImage = resolveMetaImage(doc, "meta[property=og:image]");
        List<String> images = container == null ? List.of()
                : container.select("img").stream()
                        .map(ArticleExtractor::resolveImage)
                        .filter(url -> url != null && !url.isBlank())
                        .distinct()
                        .toList();
        if ((ogImage == null || ogImage.isBlank()) && !images.isEmpty()) {
            ogImage = images.get(0);
        }
        String publishedAt = doc.selectFirst("meta[property=article:published_time]") == null ? null
                : doc.selectFirst("meta[property=article:published_time]").attr("content");

        return new ExtractedArticle(title.trim(), text.trim(), contentHtml, ogImage, images, publishedAt);
    }

    private static String resolveMetaImage(Document doc, String selector) {
        Element meta = doc.selectFirst(selector);
        if (meta == null) {
            return null;
        }
        String value = meta.attr("content").trim();
        if (value.isBlank() || isPlaceholder(value)) {
            return null;
        }
        String abs = meta.absUrl("content");
        return abs.isBlank() ? value : abs;
    }

    private static String resolveImage(Element img) {
        for (String attribute : List.of("data-original", "data-src", "data-lazy-src", "src")) {
            String value = img.attr(attribute).trim();
            if (value.isBlank() || isPlaceholder(value)) {
                continue;
            }
            String abs = img.absUrl(attribute);
            if (!abs.isBlank() && !isPlaceholder(abs)) {
                return abs;
            }
        }
        String srcset = img.attr("srcset").trim();
        if (!srcset.isBlank()) {
            String first = srcset.split(",")[0].trim().split("\\s+")[0];
            if (!first.isBlank() && !isPlaceholder(first)) {
                return img.absUrl("srcset").isBlank() ? first : first;
            }
        }
        return null;
    }

    private static boolean isPlaceholder(String url) {
        String lower = url.toLowerCase();
        return lower.startsWith("data:")
                || lower.contains("/images/v2/t.png")
                || lower.endsWith("/t.png")
                || lower.contains("ua.min.js")
                || lower.contains("block/dajia.html");
    }

    private static String firstText(Document doc, String selector) {
        Element element = doc.selectFirst(selector);
        if (element == null) {
            return "";
        }
        return "meta".equals(element.tagName()) ? element.attr("content") : element.text();
    }
}
