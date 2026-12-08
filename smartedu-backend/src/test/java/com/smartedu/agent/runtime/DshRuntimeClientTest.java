package com.smartedu.agent.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DshRuntimeClientTest {

    private HttpServer server;
    private DshRuntimeClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/sessions", this::handle);
        server.start();
        client = new DshRuntimeClient(new RestTemplate(), new ObjectMapper(),
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void createsSessionAndReadsEvents() {
        String id = client.createSession(new XiaozhiRuntime.SessionSpec("t", "sop", "manual", "tok"));
        assertEquals("rt-1", id);

        List<RuntimeEvent> events = client.events("rt-1", 0);
        assertEquals(1, events.size());
        assertEquals(1, events.get(0).seq());
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        String body = "{}";
        if (method.equals("POST") && path.equals("/v1/sessions")) {
            body = "{\"sessionId\":\"rt-1\"}";
        } else if (method.equals("GET") && path.endsWith("/events")) {
            body = "{\"events\":[{\"seq\":1,\"type\":\"system/message\",\"payload\":{}}]}";
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
