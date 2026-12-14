package com.smartedu.vo;

import com.smartedu.entity.News;

import java.time.LocalDateTime;

public record NewsStudioItemVO(
        Long id, String title, String summary, String template, Integer status,
        Integer isRecommended, Integer recommendOrder, String imageUrl, String sourceUrl,
        String sourceName, java.math.BigDecimal confidence,
        String failReason, LocalDateTime publishTime) {

    public static NewsStudioItemVO from(News news) {
        return new NewsStudioItemVO(news.getId(), news.getTitle(), news.getSummary(), news.getTemplate(),
                news.getStatus(), news.getIsRecommended(), news.getRecommendOrder(), news.getImageUrl(),
                news.getSourceUrl(), news.getSourceName(), news.getConfidence(),
                news.getFailReason(), news.getPublishTime());
    }
}
