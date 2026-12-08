package com.smartedu.agent.news;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArticleExtractorTest {

    private final ArticleExtractor extractor = new ArticleExtractor();

    @Test
    void extractsTitleBodyAndOgImage() throws Exception {
        String html = Files.readString(Path.of("src/test/resources/ithome-article.html"));

        ArticleExtractor.ExtractedArticle article =
                extractor.extract(html, "https://www.ithome.com/1/1.htm");

        assertEquals("测试新闻标题", article.title());
        assertTrue(article.text().contains("第一段正文内容"));
        assertTrue(article.text().contains("第二段正文内容"));
        assertEquals("https://img.ithome.com/newsuploadfiles/2026/12/demo.jpg", article.ogImage());
    }
}
