package com.smartedu.agent.http;

import com.smartedu.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UrlGuardTest {

    private final UrlGuard guard = new UrlGuard(host -> {
        try {
            if ("www.ithome.com".equals(host)) {
                return new InetAddress[]{InetAddress.getByName("93.184.216.34")};
            }
            if ("127.0.0.1".equals(host)) {
                return new InetAddress[]{InetAddress.getByName("127.0.0.1")};
            }
            if ("10.0.0.1".equals(host)) {
                return new InetAddress[]{InetAddress.getByName("10.0.0.1")};
            }
            return new InetAddress[]{InetAddress.getByName("93.184.216.34")};
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e);
        }
    });

    @Test
    void allowsWhitelistedPublicHost() {
        assertEquals("www.ithome.com", guard.check("https://www.ithome.com/1/1.htm").getHost());
    }

    @Test
    void rejectsNonHttpScheme() {
        assertThrows(BusinessException.class, () -> guard.check("ftp://www.ithome.com/a"));
    }

    @Test
    void rejectsHostOutsideAllowlist() {
        assertThrows(BusinessException.class, () -> guard.check("https://evil.com/a"));
    }

    @Test
    void rejectsPrivateAddressEvenIfHostLooksAllowed() {
        assertThrows(BusinessException.class, () -> guard.check("https://www.ithome.com@127.0.0.1/a"));
        assertThrows(BusinessException.class, () -> guard.check("https://127.0.0.1/a"));
    }

    @Test
    void publicModeAllowsPublicHostsButBlocksPrivate() {
        assertEquals("example.com", guard.checkPublic("https://example.com/a").getHost());
        assertThrows(com.smartedu.common.exception.BusinessException.class,
                () -> guard.checkPublic("https://127.0.0.1/a"));
    }
}
