package com.smartedu.agent.http;

import com.smartedu.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.net.URI;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/**
 * 抓取白名单与 SSRF 防护。
 */
@Component
public class UrlGuard {

    private static final Set<String> ALLOWED_HOSTS =
            Set.of("ithome.com", "www.ithome.com", "img.ithome.com");

    private final Function<String, InetAddress[]> resolver;

    public UrlGuard() {
        this(host -> {
            try {
                return InetAddress.getAllByName(host);
            } catch (UnknownHostException e) {
                throw new BusinessException(400, "域名解析失败：" + host);
            }
        });
    }

    UrlGuard(Function<String, InetAddress[]> resolver) {
        this.resolver = resolver;
    }

    public URI check(String url) {
        return check(url, true);
    }

    public URI checkPublic(String url) {
        return check(url, false);
    }

    private URI check(String url, boolean internal) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (Exception e) {
            throw new BusinessException(400, "URL 格式错误");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new BusinessException(400, "只允许 http/https");
        }
        if (uri.getUserInfo() != null) {
            throw new BusinessException(400, "URL 不允许包含用户信息");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (internal && !ALLOWED_HOSTS.contains(host)) {
            throw new BusinessException(400, "不允许抓取该域名：" + host);
        }
        InetAddress[] addresses;
        try {
            addresses = resolver.apply(host);
        } catch (Exception e) {
            throw new BusinessException(400, "域名解析失败：" + host);
        }
        for (InetAddress address : addresses) {
            if (isBlocked(address)) {
                throw new BusinessException(400, "拒绝访问内网地址");
            }
        }
        return uri;
    }

    private static boolean isBlocked(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress()
                || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        if (bytes.length == 16) {
            int first = bytes[0] & 0xff;
            return (first & 0xfe) == 0xfc || (first == 0xfe && (bytes[1] & 0xc0) == 0x80);
        }
        return false;
    }
}
