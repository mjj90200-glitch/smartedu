package com.smartedu.agent.http;

import com.smartedu.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 只抓白名单域名的 HTTP 客户端：手动跟随重定向，限制大小与超时。
 */
@Component
public class SafeHttpClient {

    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_REDIRECTS = 3;

    private final UrlGuard urlGuard;
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public SafeHttpClient(UrlGuard urlGuard) {
        this.urlGuard = urlGuard;
    }

    public String get(String url) {
        return new String(getBytes(url), StandardCharsets.UTF_8);
    }

    public String getPublic(String url) {
        return new String(getBytes(url, false), StandardCharsets.UTF_8);
    }

    public byte[] getBytes(String url) {
        return getBytes(url, true);
    }

    public byte[] getBytesPublic(String url) {
        return getBytes(url, false);
    }

    public byte[] getBytes(String url, boolean internal) {
        String current = url;
        for (int i = 0; i <= MAX_REDIRECTS; i++) {
            URI uri = internal ? urlGuard.check(current) : urlGuard.checkPublic(current);
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "SmartEdu-Xiaozhi/1.0")
                    .GET().build();
            try {
                HttpResponse<InputStream> response =
                        client.send(request, HttpResponse.BodyHandlers.ofInputStream());
                int status = response.statusCode();
                if (status >= 300 && status < 400) {
                    String location = response.headers().firstValue("Location").orElse(null);
                    response.body().close();
                    if (location == null) {
                        throw new BusinessException(400, "重定向缺少 Location");
                    }
                    current = uri.resolve(location).toString();
                    continue;
                }
                if (status < 200 || status >= 300) {
                    response.body().close();
                    throw new BusinessException(400, "抓取失败，HTTP " + status);
                }
                try (InputStream input = response.body()) {
                    return readLimited(input);
                }
            } catch (BusinessException e) {
                throw e;
            } catch (Exception e) {
                throw new BusinessException(400, "抓取失败：" + e.getMessage());
            }
        }
        throw new BusinessException(400, "重定向次数过多");
    }

    private static byte[] readLimited(InputStream input) throws Exception {
        byte[] buffer = new byte[8192];
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > MAX_BYTES) {
                throw new BusinessException(400, "响应超过 5MB");
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }
}
