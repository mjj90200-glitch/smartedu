package com.smartedu.agent.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SaveNewsHtmlToolTest {

    @Test
    @SuppressWarnings("unchecked")
    void sourcesSchemaRequiresObjectItems() {
        SaveNewsHtmlTool tool = new SaveNewsHtmlTool(null, new ObjectMapper());
        Map<String, Object> properties = (Map<String, Object>) tool.inputSchema().get("properties");
        Map<String, Object> sources = (Map<String, Object>) properties.get("sources");
        Map<String, Object> items = (Map<String, Object>) sources.get("items");

        assertEquals("array", sources.get("type"));
        assertEquals("object", items.get("type"));
        assertEquals(List.of("title", "url"), items.get("required"));
        assertTrue(((Map<?, ?>) items.get("properties")).containsKey("title"));
    }
}
