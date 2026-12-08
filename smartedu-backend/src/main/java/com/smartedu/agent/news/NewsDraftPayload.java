package com.smartedu.agent.news;

import java.util.List;

public record NewsDraftPayload(
        String sourceUrl,
        String title,
        String summary,
        List<Block> blocks,
        List<String> tags,
        List<Source> sources,
        Double confidence) {

    public record Block(String type, String text, String localPath, String caption, List<String> items) {
    }

    public record Source(String title, String url) {
    }
}
