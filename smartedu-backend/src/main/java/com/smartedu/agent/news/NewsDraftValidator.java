package com.smartedu.agent.news;

import com.smartedu.common.exception.BusinessException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.regex.Pattern;

@Component
public class NewsDraftValidator {

    private static final Pattern HTML = Pattern.compile("<[a-zA-Z!/][^>]*>");

    public void validate(NewsDraftPayload payload) {
        if (payload == null) {
            throw new BusinessException(400, "草稿不能为空");
        }
        if (!StringUtils.hasText(payload.sourceUrl())) {
            throw new BusinessException(400, "缺少来源 URL");
        }
        requireLength(payload.title(), 10, 80, "标题");
        requireLength(payload.summary(), 40, 200, "摘要");
        List<NewsDraftPayload.Block> blocks = payload.blocks();
        if (blocks == null || blocks.size() < 2) {
            throw new BusinessException(400, "正文至少需要 2 个内容块");
        }
        for (NewsDraftPayload.Block block : blocks) {
            if (block == null || !StringUtils.hasText(block.type())) {
                throw new BusinessException(400, "内容块缺少类型");
            }
            if (StringUtils.hasText(block.text()) && HTML.matcher(block.text()).find()) {
                throw new BusinessException(400, "内容块不允许包含 HTML");
            }
        }
        if (payload.sources() == null || payload.sources().isEmpty()) {
            throw new BusinessException(400, "至少需要一个来源");
        }
        if (payload.confidence() != null && (payload.confidence() < 0 || payload.confidence() > 1)) {
            throw new BusinessException(400, "置信度必须在 0-1 之间");
        }
    }

    private static void requireLength(String value, int min, int max, String label) {
        int length = value == null ? 0 : value.trim().length();
        if (length < min || length > max) {
            throw new BusinessException(400, label + "长度必须在 " + min + "-" + max + " 字");
        }
    }
}
