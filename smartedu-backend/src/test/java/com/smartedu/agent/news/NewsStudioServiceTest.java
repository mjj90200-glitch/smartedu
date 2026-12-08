package com.smartedu.agent.news;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.entity.News;
import com.smartedu.mapper.NewsMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NewsStudioServiceTest {

    private final NewsMapper newsMapper = mock(NewsMapper.class);
    private final MediaStorage mediaStorage = mock(MediaStorage.class);
    private final NewsStudioService service =
            new NewsStudioService(newsMapper, new NewsHtmlSanitizer(), new ObjectMapper(), mediaStorage);

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), News.class);
    }

    private void stubMedia() {
        when(mediaStorage.downloadToLocal(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void publishesNewNews() {
        stubMedia();
        when(newsMapper.selectOne(any())).thenReturn(null);
        when(newsMapper.insert(any(News.class))).thenAnswer(inv -> {
            ((News) inv.getArgument(0)).setId(5L);
            return 1;
        });

        Long id = service.publish(payload(), 9L);

        assertEquals(5L, id);
        ArgumentCaptor<News> captor = ArgumentCaptor.forClass(News.class);
        verify(newsMapper).insert(captor.capture());
        assertEquals(1, captor.getValue().getStatus());
        assertEquals("feature", captor.getValue().getTemplate());
        assertEquals(9L, captor.getValue().getAgentRunId());
    }

    @Test
    void rejectsPublishedDuplicate() {
        News existing = new News();
        existing.setId(1L);
        existing.setStatus(1);
        when(newsMapper.selectOne(any())).thenReturn(existing);

        assertThrows(BusinessException.class, () -> service.publish(payload(), 9L));
    }

    @Test
    void savesPendingWithStatusThree() {
        stubMedia();
        when(newsMapper.selectOne(any())).thenReturn(null);
        when(newsMapper.insert(any(News.class))).thenAnswer(inv -> {
            ((News) inv.getArgument(0)).setId(6L);
            return 1;
        });

        service.savePending(payload(), 9L);

        ArgumentCaptor<News> captor = ArgumentCaptor.forClass(News.class);
        verify(newsMapper).insert(captor.capture());
        assertEquals(3, captor.getValue().getStatus());
    }

    @Test
    void rejectsSeventhRecommendation() {
        News news = new News();
        news.setId(7L);
        when(newsMapper.selectById(7L)).thenReturn(news);
        when(newsMapper.selectCount(any())).thenReturn(6L);

        assertThrows(BusinessException.class, () -> service.setRecommended(7L, true, null));
    }

    private static NewsHtmlPayload payload() {
        return new NewsHtmlPayload(
                "https://www.ithome.com/1/1.htm",
                "这是一个足够长的测试标题",
                "这是一段足够长的测试摘要内容，用于验证新闻工作室的发布流程能够正常通过，至少需要四十个字符。",
                "feature",
                "<article class=\"news-article feature\"><h2>小标题</h2><p>第一段正文。</p><p>第二段正文。</p></article>",
                "/api/uploads/news/a.jpg",
                List.of(new NewsHtmlPayload.Source("来源", "https://www.ithome.com/1/1.htm")),
                0.8);
    }

    @Test
    void localizesExternalImagesBeforeValidation() {
        when(mediaStorage.downloadToLocal("https://img.ithome.com/a.jpg"))
                .thenReturn("/api/uploads/news/x.jpg");
        when(newsMapper.selectOne(any())).thenReturn(null);
        when(newsMapper.insert(any(News.class))).thenAnswer(inv -> {
            ((News) inv.getArgument(0)).setId(11L);
            return 1;
        });
        NewsHtmlPayload payload = new NewsHtmlPayload(
                "https://www.ithome.com/1/2.htm",
                "这是一个足够长的测试标题",
                "这是一段足够长的测试摘要内容，用于验证新闻工作室的发布流程能够正常通过，至少需要四十个字符。",
                "brief",
                "<article class=\"news-article brief\"><h2>小标题</h2><p>第一段</p><p>第二段</p><img src=\"https://img.ithome.com/a.jpg\"></article>",
                null,
                List.of(new NewsHtmlPayload.Source("来源", "https://www.ithome.com/1/2.htm")),
                0.8);

        service.publish(payload, 9L);

        ArgumentCaptor<News> captor = ArgumentCaptor.forClass(News.class);
        verify(newsMapper).insert(captor.capture());
        assertEquals(true, captor.getValue().getContentHtml().contains("/api/uploads/news/x.jpg"));
    }
}
