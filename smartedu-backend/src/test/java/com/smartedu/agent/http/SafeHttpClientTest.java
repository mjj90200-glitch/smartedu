package com.smartedu.agent.http;

import com.smartedu.common.exception.BusinessException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SafeHttpClientTest {

    @Test
    void rejectsRedirectToPrivateAddress() throws Exception {
        AtomicInteger privateHits = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/start", exchange -> {
            exchange.getResponseHeaders().add("Location", "http://127.0.0.1:1/private");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.start();
        int port = server.getAddress().getPort();

        UrlGuard guard = mock(UrlGuard.class);
        when(guard.check("http://127.0.0.1:" + port + "/start"))
                .thenReturn(URI.create("http://127.0.0.1:" + port + "/start"));
        when(guard.check("http://127.0.0.1:1/private"))
                .thenAnswer(inv -> {
                    privateHits.incrementAndGet();
                    throw new BusinessException(400, "拒绝访问内网地址");
                });

        SafeHttpClient client = new SafeHttpClient(guard);
        assertThrows(BusinessException.class, () -> client.get("http://127.0.0.1:" + port + "/start"));
        assertThrows(BusinessException.class, () -> client.get("http://127.0.0.1:1/private"));
        server.stop(0);
    }
}
