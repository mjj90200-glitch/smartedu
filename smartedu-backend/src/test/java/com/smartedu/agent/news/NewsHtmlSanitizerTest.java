package com.smartedu.agent.news;

import com.smartedu.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NewsHtmlSanitizerTest {

    private final NewsHtmlSanitizer sanitizer = new NewsHtmlSanitizer();

    @Test
    void stripsScriptsAndEventHandlers() {
        String dirty = "<article class=\"news-article feature\"><h2>标题</h2>"
                + "<p onclick=\"alert(1)\">第一段</p><p>第二段</p>"
                + "<script>alert(1)</script><a href=\"https://evil.com\">外链</a></article>";

        String clean = sanitizer.sanitize(dirty);

        assertFalse(clean.contains("<script"));
        assertFalse(clean.contains("onclick"));
        assertFalse(clean.contains("evil.com"));
    }

    @Test
    void rejectsExternalImages() {
        String dirty = "<article class=\"news-article brief\"><h2>标题</h2>"
                + "<p>第一段</p><p>第二段</p><img src=\"https://evil.com/a.jpg\"></article>";

        assertThrows(BusinessException.class, () -> sanitizer.sanitize(dirty));
    }

    @Test
    void acceptsLocalImagesAndKeepsTemplateClass() {
        String html = "<article class=\"news-article feature\"><h2>标题</h2>"
                + "<p>第一段</p><p>第二段</p><img src=\"/api/uploads/news/a.jpg\" alt=\"图\"></article>";

        String clean = sanitizer.sanitize(html);

        assertTrue(clean.contains("news-article"));
        assertTrue(clean.contains("/api/uploads/news/a.jpg"));
    }

    @Test
    void validateRequiresTwoParagraphsAndHeading() {
        assertThrows(BusinessException.class, () -> sanitizer.validate("<article><p>只有一段</p></article>"));
    }
}
