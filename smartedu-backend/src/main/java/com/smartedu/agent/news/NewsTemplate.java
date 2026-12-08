package com.smartedu.agent.news;

public enum NewsTemplate {
    FEATURE, BRIEF, VISUAL;

    public static NewsTemplate from(String value) {
        if (value == null) {
            return BRIEF;
        }
        return switch (value.toLowerCase()) {
            case "feature" -> FEATURE;
            case "visual" -> VISUAL;
            default -> BRIEF;
        };
    }

    public String cssName() {
        return name().toLowerCase();
    }
}
