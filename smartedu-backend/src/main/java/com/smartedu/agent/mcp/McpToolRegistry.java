package com.smartedu.agent.mcp;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class McpToolRegistry {

    private final Map<String, McpTool> tools = new LinkedHashMap<>();

    public McpToolRegistry(List<McpTool> toolList) {
        for (McpTool tool : toolList) {
            tools.put(tool.name(), tool);
        }
    }

    public List<McpTool> list(McpSessionContext ctx) {
        return tools.values().stream()
                .filter(tool -> ctx.allowedTools().contains(tool.name()))
                .toList();
    }

    public Object call(String name, Map<String, Object> args, McpSessionContext ctx) {
        McpTool tool = tools.get(name);
        if (tool == null || !ctx.allowedTools().contains(name)) {
            throw new AccessDeniedException("tool not allowed: " + name);
        }
        return tool.call(args == null ? Map.of() : args, ctx);
    }

    public boolean contains(String name) {
        return tools.containsKey(name);
    }
}
