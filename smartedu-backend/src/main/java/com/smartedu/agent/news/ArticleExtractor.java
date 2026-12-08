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

        String ogImage = doc.selectFirst("meta[property=og:image]") == null ? null
                : doc.selectFirst("meta[property=og:image]").attr("content");
        List<String> images = container == null ? List.of()
                : container.select("img[src]").stream().map(img -> img.absUrl("src"))
                        .filter(url -> !url.isBlank()).toList();
        String publishedAt = doc.selectFirst("meta[property=article:published_time]") == null ? null
                : doc.selectFirst("meta[property=article:published_time]").attr("content");

        return new ExtractedArticle(title.trim(), text.trim(), contentHtml, ogImage, images, publishedAt);
    }

    private static String firstText(Document doc, String selector) {
        Element element = doc.selectFirst(selector);
        if (element == null) {
            return "";
        }
        return "meta".equals(element.tagName()) ? element.attr("content") : element.text();
    }
}
