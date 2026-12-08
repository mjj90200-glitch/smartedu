package com.smartedu.agent.news;

import com.smartedu.common.exception.BusinessException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * 新闻 HTML 白名单清洗与结构校验。
 */
@Component
public class NewsHtmlSanitizer {

    private static final int MAX_BYTES = 200 * 1024;
    private static final String LOCAL_IMAGE_PREFIX = "/api/uploads/news/";
    private static final Set<String> ALLOWED_CLASSES = Set.of(
            "news-article", "feature", "brief", "visual",
            "lead", "figure", "caption", "data-list", "grid");

    private static final Safelist SAFELIST = Safelist.none()
            .addTags("article", "section", "div", "p", "h2", "h3",
                    "figure", "figcaption", "img", "blockquote", "ul", "ol", "li",
                    "strong", "em", "br")
            .addAttributes("article", "class")
            .addAttributes("section", "class")
            .addAttributes("div", "class")
            .addAttributes("figure", "class")
            .addAttributes("figcaption", "class")
            .addAttributes("img", "src", "alt")
            .addAttributes("p", "class")
            .addAttributes("ul", "class");

    public String sanitize(String html) {
        if (html == null || html.isBlank()) {
            throw new BusinessException(400, "新闻 HTML 为空");
        }
        Document raw = Jsoup.parseBodyFragment(html);
        for (Element img : raw.select("img")) {
            String src = img.attr("src");
            if (!src.startsWith(LOCAL_IMAGE_PREFIX)) {
                throw new BusinessException(400, "新闻图片必须是本地路径");
            }
        }
        String cleaned = Jsoup.clean(raw.body().html(), SAFELIST);
        Document doc = Jsoup.parseBodyFragment(cleaned);
        doc.select("[class]").forEach(element -> {
            String kept = java.util.Arrays.stream(element.className().split("\\s+"))
                    .filter(ALLOWED_CLASSES::contains)
                    .reduce((a, b) -> a + " " + b).orElse("");
            element.attr("class", kept);
        });
        return doc.body().html();
    }

    public void validate(String html) {
        sanitize(html);
        int bytes = html.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > MAX_BYTES) {
            throw new BusinessException(400, "新闻 HTML 超过 200KB");
        }
        Document doc = Jsoup.parseBodyFragment(html);
        if (doc.select("p").size() < 2) {
            throw new BusinessException(400, "新闻正文至少需要 2 段");
        }
        if (doc.select("h2").isEmpty()) {
            throw new BusinessException(400, "新闻正文至少需要 1 个小标题");
        }
    }
}
