package com.smartedu.agent.news;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.entity.NewsAgentPreference;
import com.smartedu.mapper.NewsAgentPreferenceMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class NewsPreferenceService {

    private final NewsAgentPreferenceMapper preferenceMapper;

    public NewsPreferenceService(NewsAgentPreferenceMapper preferenceMapper) {
        this.preferenceMapper = preferenceMapper;
    }

    public List<NewsAgentPreference> list(Long adminId) {
        return preferenceMapper.selectList(new LambdaQueryWrapper<NewsAgentPreference>()
                .eq(adminId != null, NewsAgentPreference::getAdminId, adminId)
                .orderByDesc(NewsAgentPreference::getWeight)
                .orderByDesc(NewsAgentPreference::getUpdatedAt));
    }

    public NewsAgentPreference upsert(Long adminId, String topic, Double weight, String note) {
        if (!StringUtils.hasText(topic)) {
            throw new BusinessException(400, "主题不能为空");
        }
        String cleaned = topic.trim();
        if (cleaned.length() > 100) {
            throw new BusinessException(400, "主题最多 100 字");
        }
        NewsAgentPreference existing = preferenceMapper.selectOne(new LambdaQueryWrapper<NewsAgentPreference>()
                .eq(NewsAgentPreference::getAdminId, adminId)
                .eq(NewsAgentPreference::getTopic, cleaned)
                .last("LIMIT 1"));
        NewsAgentPreference preference = existing == null ? new NewsAgentPreference() : existing;
        preference.setAdminId(adminId);
        preference.setTopic(cleaned);
        double value = weight == null ? 0.5 : Math.max(0, Math.min(1, weight));
        preference.setWeight(BigDecimal.valueOf(value));
        preference.setNote(note == null ? null : note.substring(0, Math.min(500, note.length())));
        preference.setUpdatedAt(LocalDateTime.now());
        if (existing == null) {
            preferenceMapper.insert(preference);
        } else {
            preferenceMapper.updateById(preference);
        }
        return preference;
    }

    public void delete(Long id, Long adminId) {
        NewsAgentPreference preference = preferenceMapper.selectById(id);
        if (preference == null) {
            return;
        }
        if (adminId != null && !adminId.equals(preference.getAdminId())) {
            throw new BusinessException(403, "不能删除其他管理员的偏好");
        }
        preferenceMapper.deleteById(id);
    }

    public String topics(Long adminId) {
        return list(adminId).stream().limit(5)
                .map(NewsAgentPreference::getTopic)
                .collect(Collectors.joining("、"));
    }
}
