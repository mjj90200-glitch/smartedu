package com.smartedu.agent.mcp;

import java.util.Set;

/**
 * 一次 MCP 请求的会话上下文，身份来自 Token，不来自工具参数。
 */
public record McpSessionContext(Long sessionId, Long actorId, String mode, Set<String> allowedTools) {
}
