package com.smartedu.agent.news;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArticleExtractorTest {

    private final ArticleExtractor extractor = new ArticleExtractor();

    @Test
    void usesLazyLoadedImageUrlsAndSkipsPlaceholders() {
        String html = "<html><head><meta property=\"og:image\" content=\"//img.ithome.com/cover.jpg\"></head>"
                + "<body><div class=\"post_content\"><p>正文</p>"
                + "<img src=\"//img.ithome.com/images/v2/t.png\" data-original=\"https://img.ithome.com/a.jpg\">"
                + "<img src=\"//img.ithome.com/images/v2/t.png\" data-src=\"//img.ithome.com/b.jpg\">"
                + "</div></body></html>";

        ArticleExtractor.ExtractedArticle article =
                extractor.extract(html, "https://www.ithome.com/1/038/990.htm");

        assertTrue(article.images().contains("https://img.ithome.com/a.jpg"));
        assertTrue(article.images().contains("https://img.ithome.com/b.jpg"));
        assertFalse(article.images().stream().anyMatch(url -> url.contains("t.png")));
        assertEquals("https://img.ithome.com/cover.jpg", article.ogImage());
    }

    @Test
    void fallsBackToFirstImageWhenOgImageMissing() {
        String html = "<html><body><div class=\"post_content\"><p>正文</p>"
                + "<img src=\"//img.ithome.com/images/v2/t.png\" data-original=\"https://img.ithome.com/a.jpg\">"
                + "</div></body></html>";

        ArticleExtractor.ExtractedArticle article =
                extractor.extract(html, "https://www.ithome.com/1/038/990.htm");

        assertEquals("https://img.ithome.com/a.jpg", article.ogImage());
    }
}
