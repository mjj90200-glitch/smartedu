package com.smartedu.agent.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartedu.service.XiaozhiSessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

/**
 * MCP 入口鉴权：每会话一次性 Token → McpSessionContext。
 * 身份只来自 Token，绝不来自工具参数。
 */
@Component
public class McpTokenFilter extends OncePerRequestFilter {

    private final XiaozhiSessionService sessionService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public McpTokenFilter(XiaozhiSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().endsWith("/mcp");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        String token = header != null && header.startsWith("Bearer ") ? header.substring(7) : null;
        McpSessionContext context = sessionService.resolve(token);
        if (context == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getWriter(), Map.of("code", 401, "message", "无效的 MCP Token"));
            return;
        }
        McpContextHolder.set(context);
        try {
            chain.doFilter(request, response);
        } finally {
            McpContextHolder.clear();
        }
    }
}
