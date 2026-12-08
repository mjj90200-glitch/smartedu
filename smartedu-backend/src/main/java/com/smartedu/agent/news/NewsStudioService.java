package com.smartedu.agent.news;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.entity.News;
import com.smartedu.mapper.NewsMapper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 新闻工作室发布/待确认/推荐。
 */
@Service
public class NewsStudioService {

    public static final int MAX_RECOMMENDED = 6;

    private final NewsMapper newsMapper;
    private final NewsHtmlSanitizer sanitizer;
    private final ObjectMapper objectMapper;
    private final MediaStorage mediaStorage;

    public NewsStudioService(NewsMapper newsMapper, NewsHtmlSanitizer sanitizer,
                             ObjectMapper objectMapper, MediaStorage mediaStorage) {
        this.newsMapper = newsMapper;
        this.sanitizer = sanitizer;
        this.objectMapper = objectMapper;
        this.mediaStorage = mediaStorage;
    }

    public Long publish(NewsHtmlPayload payload, Long sessionId) {
        return save(payload, sessionId, 1);
    }

    public Long savePending(NewsHtmlPayload payload, Long sessionId) {
        return save(payload, sessionId, 3);
    }

    private Long save(NewsHtmlPayload payload, Long sessionId, int status) {
        validate(payload);
        News existing = newsMapper.selectOne(new LambdaQueryWrapper<News>()
                .eq(News::getSourceUrl, payload.sourceUrl()).last("LIMIT 1"));
        if (existing != null && Integer.valueOf(1).equals(existing.getStatus())) {
            throw new BusinessException(409, "同源新闻已发布");
        }
        boolean insert = existing == null;
        News news = insert ? new News() : existing;
        if (insert) {
            news.setSourceUrl(payload.sourceUrl());
            news.setNewsType(2);
            news.setIsTop(0);
            news.setIsManual(1);
            news.setAiGenerated(1);
            news.setCreateTime(LocalDateTime.now());
        }
        news.setStatus(status);
        news.setTitle(payload.title().trim());
        news.setSummary(payload.summary().trim());
        String localizedHtml = localizeImages(payload.html());
        news.setContentHtml(sanitizer.sanitize(localizedHtml));
        news.setTemplate(NewsTemplate.from(payload.template()).cssName());
        news.setImageUrl(payload.coverUrl() == null ? null : mediaStorage.downloadToLocal(payload.coverUrl()));
        news.setSources(writeJson(payload.sources()));
        news.setConfidence(payload.confidence() == null ? null : BigDecimal.valueOf(payload.confidence()));
        news.setAgentRunId(sessionId);
        news.setFailReason(null);
        news.setPublishTime(LocalDateTime.now());
        news.setUpdateTime(LocalDateTime.now());
        if (insert) {
            newsMapper.insert(news);
        } else {
            newsMapper.updateById(news);
        }
        return news.getId();
    }

    public void publishPending(Long id) {
        News news = require(id);
        if (!Integer.valueOf(3).equals(news.getStatus())) {
            throw new BusinessException(400, "只有待确认新闻可以发布");
        }
        news.setStatus(1);
        news.setPublishTime(LocalDateTime.now());
        news.setUpdateTime(LocalDateTime.now());
        newsMapper.updateById(news);
    }

    public void setRecommended(Long id, boolean recommended, Integer order) {
        News news = require(id);
        if (recommended) {
            long count = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                    .eq(News::getIsRecommended, 1)
                    .ne(News::getId, id));
            if (count >= MAX_RECOMMENDED) {
                throw new BusinessException(400, "推荐位最多 6 条");
            }
            news.setIsRecommended(1);
            news.setRecommendOrder(order == null ? (int) count + 1 : order);
        } else {
            news.setIsRecommended(0);
            news.setRecommendOrder(0);
        }
        newsMapper.updateById(news);
    }

    public void archive(Long id) {
        News news = require(id);
        news.setStatus(2);
        news.setIsRecommended(0);
        news.setUpdateTime(LocalDateTime.now());
        newsMapper.updateById(news);
    }

    public void edit(Long id, String title, String summary, String html) {
        News news = require(id);
        requireLength(title, 10, 80, "标题");
        requireLength(summary, 40, 200, "摘要");
        if (html != null && !html.isBlank()) {
            news.setContentHtml(sanitizer.sanitize(html));
        }
        news.setTitle(title.trim());
        news.setSummary(summary.trim());
        news.setUpdateTime(LocalDateTime.now());
        newsMapper.updateById(news);
    }

    public News preview(Long id) {
        return require(id);
    }

    private News require(Long id) {
        News news = newsMapper.selectById(id);
        if (news == null) {
            throw new BusinessException(404, "新闻不存在");
        }
        return news;
    }

    private String localizeImages(String html) {
        Document doc = Jsoup.parseBodyFragment(html);
        for (org.jsoup.nodes.Element img : doc.select("img")) {
            String src = img.attr("src");
            if (src.startsWith("http://") || src.startsWith("https://")) {
                img.attr("src", mediaStorage.downloadToLocal(src));
            }
        }
        return doc.body().html();
    }

    private void validate(NewsHtmlPayload payload) {
        if (payload == null || !StringUtils.hasText(payload.sourceUrl())) {
            throw new BusinessException(400, "缺少来源 URL");
        }
        requireLength(payload.title(), 10, 80, "标题");
        requireLength(payload.summary(), 40, 200, "摘要");
        if (payload.sources() == null || payload.sources().isEmpty()) {
            throw new BusinessException(400, "至少需要一个来源");
        }
        if (payload.coverUrl() != null && !payload.coverUrl().startsWith("/api/uploads/news/")) {
            throw new BusinessException(400, "封面必须是本地图片");
        }
        sanitizer.validate(payload.html());
    }

    private static void requireLength(String value, int min, int max, String label) {
        int length = value == null ? 0 : value.trim().length();
        if (length < min || length > max) {
            throw new BusinessException(400, label + "长度必须在 " + min + "-" + max + " 字");
        }
    }

    private String writeJson(List<NewsHtmlPayload.Source> sources) {
        try {
            return objectMapper.writeValueAsString(sources);
        } catch (Exception e) {
            throw new IllegalStateException("序列化来源失败", e);
        }
    }
}
