package com.smartedu.agent.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartedu.service.XiaozhiSessionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class McpControllerTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private XiaozhiSessionService sessionService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        sessionService = mock(XiaozhiSessionService.class);
        McpTool echo = new McpTool() {
            public String name() { return "echo"; }
            public String description() { return "echo tool"; }
            public Map<String, Object> inputSchema() { return Map.of("type", "object"); }
            public Object call(Map<String, Object> args, McpSessionContext ctx) { return "pong"; }
        };
        McpToolRegistry registry = new McpToolRegistry(List.of(echo));
        mockMvc = MockMvcBuilders.standaloneSetup(new McpController(registry, mapper))
                .addFilter(new McpTokenFilter(sessionService))
                .build();
        when(sessionService.resolve("good-token"))
                .thenReturn(new McpSessionContext(1L, 1L, "manual", Set.of("echo")));
    }

    @Test
    void initializeHandshake() throws Exception {
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2025-11-25\"}}"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("deepseek-harness-sdk-runtime")));
    }

    @Test
    void listsToolsForSession() throws Exception {
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("echo")));
    }

    @Test
    void rejectsInvalidToken() throws Exception {
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer bad")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/list\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void discoverFallsBackWithMethodNotFound() throws Exception {
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"server/discover\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("-32601")));
    }
}
