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
        String canonicalUrl = canonicalUrl(payload.sourceUrl());
        String localizedHtml = localizeImages(payload.html());
        String cover = payload.coverUrl() == null ? null : mediaStorage.downloadToLocal(payload.coverUrl());
        validate(payload, localizedHtml, cover);
        long produced = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .eq(News::getAgentRunId, sessionId)
                .eq(News::getAiGenerated, 1)
                .eq(News::getStatus, 1));
        if (produced >= 10) {
            throw new BusinessException(400, "单次抓取最多 10 条");
        }
        News existing = newsMapper.selectOne(new LambdaQueryWrapper<News>()
                .eq(News::getSourceUrl, canonicalUrl).last("LIMIT 1"));
        if (existing != null && Integer.valueOf(1).equals(existing.getStatus())) {
            throw new BusinessException(409, "同源新闻已发布");
        }
        if (existing != null && Integer.valueOf(2).equals(existing.getStatus())) {
            throw new BusinessException(409, "同源新闻已下架，跳过");
        }
        boolean insert = existing == null;
        News news = insert ? new News() : existing;
        if (insert) {
            news.setSourceUrl(canonicalUrl);
            news.setNewsType(2);
            news.setIsTop(0);
            news.setIsManual(1);
            news.setAiGenerated(1);
            news.setCreateTime(LocalDateTime.now());
        }
        news.setStatus(status);
        news.setTitle(payload.title().trim());
        news.setSummary(payload.summary().trim());
        news.setContentHtml(sanitizer.sanitize(localizedHtml));
        news.setTemplate(NewsTemplate.from(payload.template()).cssName());
        news.setImageUrl(cover);
        news.setSources(writeJson(payload.sources()));
        if (!payload.sources().isEmpty()) {
            news.setSourceName(sourceLabel(payload.sources().get(0)));
        }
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

    public void moveRecommended(Long id, int delta) {
        News news = require(id);
        if (!Integer.valueOf(1).equals(news.getIsRecommended())) {
            throw new BusinessException(400, "该新闻不在推荐位");
        }
        List<News> recommended = newsMapper.selectList(new LambdaQueryWrapper<News>()
                .eq(News::getIsRecommended, 1)
                .orderByAsc(News::getRecommendOrder)
                .orderByAsc(News::getId));
        int index = -1;
        for (int i = 0; i < recommended.size(); i++) {
            if (recommended.get(i).getId().equals(id)) {
                index = i;
                break;
            }
        }
        int target = index + delta;
        if (index < 0 || target < 0 || target >= recommended.size()) {
            return;
        }
        News other = recommended.get(target);
        int mine = index + 1;
        int theirs = target + 1;
        news.setRecommendOrder(theirs);
        other.setRecommendOrder(mine);
        newsMapper.updateById(news);
        newsMapper.updateById(other);
    }

    public void archive(Long id) {
        News news = require(id);
        news.setStatus(2);
        news.setIsRecommended(0);
        news.setUpdateTime(LocalDateTime.now());
        newsMapper.updateById(news);
    }

    public void edit(Long id, String title, String summary, String html, String template) {
        News news = require(id);
        requireLength(title, 10, 80, "标题");
        requireLength(summary, 40, 200, "摘要");
        if (html != null && !html.isBlank()) {
            news.setContentHtml(sanitizer.sanitize(html));
        }
        if (template != null && !template.isBlank()) {
            news.setTemplate(NewsTemplate.from(template).cssName());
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

    private void validate(NewsHtmlPayload payload, String localizedHtml, String cover) {
        if (payload == null || !StringUtils.hasText(payload.sourceUrl())) {
            throw new BusinessException(400, "缺少来源 URL");
        }
        requireLength(payload.title(), 10, 80, "标题");
        requireLength(payload.summary(), 40, 200, "摘要");
        if (payload.sources() == null || payload.sources().isEmpty()) {
            throw new BusinessException(400, "至少需要一个来源");
        }
        if (cover != null && !cover.startsWith("/api/uploads/news/")) {
            throw new BusinessException(400, "封面必须是本地图片");
        }
        sanitizer.validate(localizedHtml);
    }

    private static void requireLength(String value, int min, int max, String label) {
        int length = value == null ? 0 : value.trim().length();
        if (length < min || length > max) {
            throw new BusinessException(400, label + "长度必须在 " + min + "-" + max + " 字");
        }
    }

    public void recordFailure(String sourceUrl, String title, String reason, Long sessionId) {
        if (!StringUtils.hasText(sourceUrl)) {
            return;
        }
        String canonical = canonicalUrl(sourceUrl);
        News existing = newsMapper.selectOne(new LambdaQueryWrapper<News>()
                .eq(News::getSourceUrl, canonical).last("LIMIT 1"));
        if (existing != null) {
            return;
        }
        News failure = new News();
        failure.setSourceUrl(canonical);
        failure.setTitle((title == null || title.isBlank() ? "抓取失败：" + canonical : title));
        if (failure.getTitle().length() > 200) {
            failure.setTitle(failure.getTitle().substring(0, 200));
        }
        failure.setStatus(0);
        failure.setAiGenerated(1);
        failure.setAgentRunId(sessionId);
        failure.setFailReason(reason == null ? "未知错误" : reason.substring(0, Math.min(500, reason.length())));
        failure.setNewsType(2);
        failure.setIsTop(0);
        failure.setIsManual(1);
        failure.setCreateTime(LocalDateTime.now());
        failure.setUpdateTime(LocalDateTime.now());
        newsMapper.insert(failure);
    }

    private static String sourceLabel(NewsHtmlPayload.Source source) {
        String title = source.title() == null ? "" : source.title().trim();
        int colon = title.indexOf('：');
        if (colon < 0) {
            colon = title.indexOf(':');
        }
        if (colon > 0 && colon <= 20) {
            return title.substring(0, colon);
        }
        try {
            java.net.URI uri = java.net.URI.create(source.url());
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
            if (host.contains("ithome.com")) {
                return "IT之家";
            }
            if (host.contains("abc.net.au")) {
                return "ABC News";
            }
            return host.replace("www.", "");
        } catch (Exception e) {
            return title.length() > 50 ? title.substring(0, 50) : title;
        }
    }

    private static String canonicalUrl(String url) {
        try {
            java.net.URI uri = java.net.URI.create(url.trim());
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
            String path = uri.getPath() == null ? "" : uri.getPath();
            while (path.endsWith("/") && path.length() > 1) {
                path = path.substring(0, path.length() - 1);
            }
            String query = uri.getQuery();
            String keptQuery = "";
            if (query != null) {
                keptQuery = java.util.Arrays.stream(query.split("&"))
                        .filter(part -> !part.startsWith("utm_") && !part.startsWith("spm="))
                        .reduce((a, b) -> a + "&" + b).orElse("");
            }
            return uri.getScheme() + "://" + host + path + (keptQuery.isBlank() ? "" : "?" + keptQuery);
        } catch (Exception e) {
            return url.trim();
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
