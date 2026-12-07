package com.smartedu.agent.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 最小 MCP streamable-http 服务端（SSE 响应）。
 *
 * <p>与 dsh-mcp-client 验证过的协议：initialize / notifications/initialized /
 * tools/list / tools/call / ping；server/discover 必须返回 -32601 触发客户端回退。</p>
 */
@RestController
public class McpController {

    private static final String PROTOCOL_VERSION = "2025-11-25";

    private final McpToolRegistry registry;
    private final ObjectMapper objectMapper;

    public McpController(McpToolRegistry registry, ObjectMapper objectMapper) {
        this.registry = registry;
        this.objectMapper = objectMapper;
    }

    @PostMapping(value = "/mcp", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = "text/event-stream")
    public ResponseEntity<String> rpc(@RequestBody JsonNode request) {
        JsonNode id = request.get("id");
        String method = request.path("method").asText();

        if (id == null || id.isNull()) {
            return ResponseEntity.accepted().build();
        }

        McpSessionContext context = McpContextHolder.get();
        if (context == null) {
            return ResponseEntity.status(401).build();
        }

        if ("server/discover".equals(method)) {
            return sse(error(id, -32601, "Method not found"));
        }

        Object result = switch (method) {
            case "initialize" -> Map.of(
                    "protocolVersion", request.path("params").path("protocolVersion").asText(PROTOCOL_VERSION),
                    "capabilities", Map.of("tools", Map.of()),
                    "serverInfo", Map.of("name", "deepseek-harness-sdk-runtime", "version", "0.0.1"));
            case "ping" -> Map.of();
            case "tools/list" -> Map.of("tools", toolDescriptors(context));
            case "tools/call" -> callTool(request, context);
            default -> null;
        };

        if (result == null) {
            return sse(error(id, -32601, "Method not found: " + method));
        }
        return sse(ok(id, result));
    }

    private List<Map<String, Object>> toolDescriptors(McpSessionContext context) {
        return registry.list(context).stream()
                .map(tool -> {
                    Map<String, Object> descriptor = new LinkedHashMap<>();
                    descriptor.put("name", tool.name());
                    descriptor.put("description", tool.description());
                    descriptor.put("inputSchema", tool.inputSchema());
                    return descriptor;
                })
                .toList();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> callTool(JsonNode request, McpSessionContext context) {
        String name = request.path("params").path("name").asText();
        JsonNode argsNode = request.path("params").path("arguments");
        Map<String, Object> args = argsNode.isObject()
                ? objectMapper.convertValue(argsNode, Map.class)
                : Map.of();
        try {
            Object value = registry.call(name, args, context);
            String text = value instanceof String s ? s : objectMapper.writeValueAsString(value);
            return Map.of("content", List.of(Map.of("type", "text", "text", text)), "isError", false);
        } catch (Exception e) {
            return Map.of("content", List.of(Map.of("type", "text", "text", "Error: " + e.getMessage())),
                    "isError", true);
        }
    }

    private ResponseEntity<String> sse(Map<String, Object> payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("text/event-stream"))
                    .body("event: message\ndata: " + json + "\n\n");
        } catch (Exception e) {
            throw new IllegalStateException("serialize MCP response failed", e);
        }
    }

    private static Map<String, Object> ok(JsonNode id, Object result) {
        return Map.of("jsonrpc", "2.0", "id", rawId(id), "result", result);
    }

    private static Map<String, Object> error(JsonNode id, int code, String message) {
        return Map.of("jsonrpc", "2.0", "id", rawId(id),
                "error", Map.of("code", code, "message", message));
    }

    private static Object rawId(JsonNode id) {
        if (id.isNumber()) {
            return id.asLong();
        }
        return id.asText();
    }
}
