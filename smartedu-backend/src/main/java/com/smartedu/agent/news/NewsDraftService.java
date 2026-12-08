package com.smartedu.agent.news;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartedu.entity.News;
import com.smartedu.mapper.NewsMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 草稿保存：按 source_url 幂等，只写 status=0。
 */
@Service
public class NewsDraftService {

    private final NewsMapper newsMapper;
    private final NewsDraftValidator validator;
    private final ObjectMapper objectMapper;

    public NewsDraftService(NewsMapper newsMapper, NewsDraftValidator validator, ObjectMapper objectMapper) {
        this.newsMapper = newsMapper;
        this.validator = validator;
        this.objectMapper = objectMapper;
    }

    public Long save(NewsDraftPayload payload, Long sessionId) {
        validator.validate(payload);
        News news = newsMapper.selectOne(new LambdaQueryWrapper<News>()
                .eq(News::getSourceUrl, payload.sourceUrl())
                .last("LIMIT 1"));
        if (news != null && Integer.valueOf(1).equals(news.getStatus())) {
            throw new com.smartedu.common.exception.BusinessException(409, "同源新闻已发布，不能覆盖");
        }
        if (news != null && !Integer.valueOf(1).equals(news.getAiGenerated())) {
            throw new com.smartedu.common.exception.BusinessException(409, "同源存在人工草稿，不能覆盖");
        }
        boolean insert = news == null;
        if (insert) {
            news = new News();
            news.setSourceUrl(payload.sourceUrl());
            news.setNewsType(2);
            news.setIsTop(0);
            news.setIsManual(1);
            news.setAiGenerated(1);
            news.setCreateTime(LocalDateTime.now());
        }
        news.setStatus(0);
        news.setTitle(payload.title().trim());
        news.setSummary(payload.summary().trim());
        news.setContent(summaryToContent(payload));
        news.setContentBlocks(writeJson(payload.blocks()));
        news.setSources(writeJson(payload.sources()));
        news.setConfidence(payload.confidence() == null ? null : BigDecimal.valueOf(payload.confidence()));
        news.setImageUrl(coverPath(payload));
        news.setPublishTime(LocalDateTime.now());
        news.setUpdateTime(LocalDateTime.now());
        news.setAgentRunId(sessionId);
        if (insert) {
            newsMapper.insert(news);
        } else {
            newsMapper.updateById(news);
        }
        return news.getId();
    }

    private String summaryToContent(NewsDraftPayload payload) {
        return payload.blocks().stream()
                .filter(block -> "paragraph".equals(block.type()) && block.text() != null)
                .map(NewsDraftPayload.Block::text)
                .reduce((a, b) -> a + "\n\n" + b)
                .orElse(payload.summary());
    }

    private String coverPath(NewsDraftPayload payload) {
        return payload.blocks().stream()
                .filter(block -> "image".equals(block.type()) && block.localPath() != null)
                .map(NewsDraftPayload.Block::localPath)
                .findFirst().orElse(null);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("序列化草稿失败", e);
        }
    }
}
