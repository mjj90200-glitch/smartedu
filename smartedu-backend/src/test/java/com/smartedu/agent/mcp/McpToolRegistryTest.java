package com.smartedu.agent.mcp;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class McpToolRegistryTest {

    private final McpTool echo = new McpTool() {
        public String name() { return "echo"; }
        public String description() { return "echo"; }
        public Map<String, Object> inputSchema() { return Map.of("type", "object"); }
        public Object call(Map<String, Object> args, McpSessionContext ctx) { return args.get("text"); }
    };

    private final McpTool secret = new McpTool() {
        public String name() { return "secret"; }
        public String description() { return "secret"; }
        public Map<String, Object> inputSchema() { return Map.of("type", "object"); }
        public Object call(Map<String, Object> args, McpSessionContext ctx) { return "no"; }
    };

    private final McpToolRegistry registry = new McpToolRegistry(List.of(echo, secret));

    @Test
    void listsOnlyAllowedTools() {
        McpSessionContext ctx = new McpSessionContext(1L, 1L, "manual", Set.of("echo"));
        assertEquals(List.of("echo"), registry.list(ctx).stream().map(McpTool::name).toList());
    }

    @Test
    void rejectsToolOutsideAllowlist() {
        McpSessionContext ctx = new McpSessionContext(1L, 1L, "manual", Set.of("echo"));
        assertThrows(AccessDeniedException.class, () -> registry.call("secret", Map.of(), ctx));
    }
}
