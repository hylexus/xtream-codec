/*
 * Copyright 2024-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.hylexus.xtream.codec.base.web.handler;

import io.github.hylexus.xtream.codec.base.web.annotation.ClientIp;
import io.github.hylexus.xtream.codec.base.web.handler.servlet.ClientIpArgumentResolverServlet;
import io.github.hylexus.xtream.codec.base.web.utils.XtreamWebUtils;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.core.MethodParameter;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * @author Codex (AI)
 */
class ClientIpArgumentResolverTest {

    // ---- XtreamWebUtils.getClientIp (header provider 路径) ----

    @Test
    void xForwardedForHeaderWins() {
        final Optional<String> ip = XtreamWebUtils.getClientIp(
                header -> "X-Forwarded-For".equals(header) ? "203.0.113.10, 10.0.0.1" : null
        );
        // 多值时取第一个
        assertEquals("203.0.113.10", ip.orElse(null));
    }

    @Test
    void unknownHeaderValuesAreSkipped() {
        final Optional<String> ip = XtreamWebUtils.getClientIp(
                header -> "X-Forwarded-For".equals(header) ? "unknown" : "10.0.0.1"
        );
        // unknown 值被跳过，落到下一个 header
        assertEquals("10.0.0.1", ip.orElse(null));
    }

    @Test
    void noHeadersYieldsEmpty() {
        final Optional<String> ip = XtreamWebUtils.getClientIp(header -> null);
        assertEquals(true, ip.isEmpty());
    }

    @Test
    void remoteAddressUsedAsFallback() throws UnknownHostException {
        final var remote = new InetSocketAddress(InetAddress.getByName("192.0.2.55"), 8080);
        final Optional<String> ip = XtreamWebUtils.getClientIp(header -> null, remote);
        assertEquals("192.0.2.55", ip.orElse(null));
    }

    // ---- XtreamWebUtils.filterClientIp ----

    @Test
    void nullIpReturnsNullCallback() {
        assertEquals("fallback", XtreamWebUtils.filterClientIp(null, "fallback", false, "127.0.0.1"));
    }

    @Test
    void localhostIpReturnsLocalhostValue() {
        assertEquals("127.0.0.1", XtreamWebUtils.filterClientIp("127.0.0.1", "fb", false, "127.0.0.1"));
    }

    @Test
    void localhostIpWithIgnoreReturnsNull() {
        assertNull(XtreamWebUtils.filterClientIp("127.0.0.1", "fb", true, "127.0.0.1"));
    }

    @Test
    void ipv6LoopbackIsRecognizedAsLocalhost() {
        assertEquals(true, XtreamWebUtils.isLocalhost("0:0:0:0:0:0:0:1"));
    }

    @Test
    void nullPlaceholderIsFilteredToNull() {
        assertNull(XtreamWebUtils.filterNullIp("<<<NULL>>>"));
        assertEquals("normal", XtreamWebUtils.filterNullIp("normal"));
    }

    // ---- ClientIpArgumentResolverServlet.getClientIp ----

    @Test
    void servletGetClientIpPrefersHeaderOverRemoteAddr() {
        final var request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "198.51.100.7");
        request.setRemoteAddr("10.0.0.9");
        assertEquals("198.51.100.7", ClientIpArgumentResolverServlet.getClientIp(request).orElse(null));
    }

    @Test
    void servletGetClientIpFallsBackToRemoteAddr() {
        final var request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.9");
        assertEquals("10.0.0.9", ClientIpArgumentResolverServlet.getClientIp(request).orElse(null));
    }

    @Test
    void servletGetClientIpWithNoHeaderAndNullRemoteAddr() {
        final var request = new MockHttpServletRequest();
        // MockHttpServletRequest 默认 remoteAddr 是 127.0.0.1，需显式置空
        request.setRemoteAddr(null);
        assertEquals(true, ClientIpArgumentResolverServlet.getClientIp(request).isEmpty());
    }
}
