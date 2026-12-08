package com.smartedu.agent.tools;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.agent.mcp.McpSessionContext;
import com.smartedu.agent.mcp.McpTool;
import com.smartedu.entity.NewsAgentPreference;
import com.smartedu.mapper.NewsAgentPreferenceMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Component
public class SaveNewsPreferenceTool implements McpTool {

    private final NewsAgentPreferenceMapper preferenceMapper;

    public SaveNewsPreferenceTool(NewsAgentPreferenceMapper preferenceMapper) {
        this.preferenceMapper = preferenceMapper;
    }

    @Override
    public String name() {
        return "news_save_preference";
    }

    @Override
    public String description() {
        return "记住管理员对新闻选题的偏好，例如「明天多抓 AI」。下次抓取会作为上下文。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of("type", "object", "properties", Map.of(
                "topic", Map.of("type", "string"),
                "weight", Map.of("type", "number"),
                "note", Map.of("type", "string")),
                "required", List.of("topic"), "additionalProperties", false);
    }

    @Override
    public Object call(Map<String, Object> args, McpSessionContext ctx) {
        String topic = String.valueOf(args.get("topic"));
        NewsAgentPreference existing = preferenceMapper.selectOne(new LambdaQueryWrapper<NewsAgentPreference>()
                .eq(NewsAgentPreference::getAdminId, ctx.actorId())
                .eq(NewsAgentPreference::getTopic, topic)
                .last("LIMIT 1"));
        NewsAgentPreference preference = existing == null ? new NewsAgentPreference() : existing;
        preference.setAdminId(ctx.actorId());
        preference.setTopic(topic);
        Object weight = args.get("weight");
        preference.setWeight(weight instanceof Number n ? BigDecimal.valueOf(n.doubleValue()) : BigDecimal.valueOf(0.5));
        preference.setNote(args.get("note") == null ? null : String.valueOf(args.get("note")));
        preference.setUpdatedAt(LocalDateTime.now());
        if (existing == null) {
            preferenceMapper.insert(preference);
        } else {
            preferenceMapper.updateById(preference);
        }
        return Map.of("topic", topic, "saved", true);
    }
}
