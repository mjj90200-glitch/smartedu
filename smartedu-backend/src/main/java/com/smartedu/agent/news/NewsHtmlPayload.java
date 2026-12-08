package com.smartedu.agent.news;

import java.util.List;

public record NewsHtmlPayload(
        String sourceUrl,
        String title,
        String summary,
        String template,
        String html,
        String coverUrl,
        List<Source> sources,
        Double confidence) {

    public record Source(String title, String url) {
    }
}
