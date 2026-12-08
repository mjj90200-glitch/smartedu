package com.smartedu.agent.news;

import com.smartedu.common.exception.BusinessException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.regex.Pattern;

@Component
public class NewsDraftValidator {

    private static final Pattern HTML = Pattern.compile("<[a-zA-Z!/][^>]*>");
    private static final java.util.Set<String> TYPES =
            java.util.Set.of("paragraph", "heading", "image", "quote", "list");

    public void validate(NewsDraftPayload payload) {
        if (payload == null) {
            throw new BusinessException(400, "草稿不能为空");
        }
        if (!StringUtils.hasText(payload.sourceUrl())) {
            throw new BusinessException(400, "缺少来源 URL");
        }
        requireHttpUrl(payload.sourceUrl(), "sourceUrl");
        requireLength(payload.title(), 10, 80, "标题");
        requireLength(payload.summary(), 40, 200, "摘要");
        List<NewsDraftPayload.Block> blocks = payload.blocks();
        if (blocks == null || blocks.size() < 2) {
            throw new BusinessException(400, "正文至少需要 2 个内容块");
        }
        for (NewsDraftPayload.Block block : blocks) {
            if (block == null || !TYPES.contains(block.type())) {
                throw new BusinessException(400, "不支持的内容块类型");
            }
            checkText(block.text(), "内容块");
            checkText(block.caption(), "图注");
            if (block.items() != null) {
                for (String item : block.items()) {
                    checkText(item, "列表项");
                }
            }
        }
        for (NewsDraftPayload.Source source : payload.sources()) {
            if (source == null) {
                throw new BusinessException(400, "来源不能为空");
            }
            requireHttpUrl(source.url(), "来源 URL");
            checkText(source.title(), "来源标题");
        }
        checkText(payload.title(), "标题");
        checkText(payload.summary(), "摘要");
        if (payload.sources() == null || payload.sources().isEmpty()) {
            throw new BusinessException(400, "至少需要一个来源");
        }
        if (payload.confidence() != null && (payload.confidence() < 0 || payload.confidence() > 1)) {
            throw new BusinessException(400, "置信度必须在 0-1 之间");
        }
    }

    private static void checkText(String value, String label) {
        if (StringUtils.hasText(value) && HTML.matcher(value).find()) {
            throw new BusinessException(400, label + "不允许包含 HTML");
        }
    }

    private static void requireHttpUrl(String value, String label) {
        try {
            java.net.URI uri = java.net.URI.create(value);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
            if (!scheme.equals("http") && !scheme.equals("https")) {
                throw new BusinessException(400, label + "必须是 http/https");
            }
        } catch (IllegalArgumentException e) {
            throw new BusinessException(400, label + "格式错误");
        }
    }

    private static void requireLength(String value, int min, int max, String label) {
        int length = value == null ? 0 : value.trim().length();
        if (length < min || length > max) {
            throw new BusinessException(400, label + "长度必须在 " + min + "-" + max + " 字");
        }
    }
}
