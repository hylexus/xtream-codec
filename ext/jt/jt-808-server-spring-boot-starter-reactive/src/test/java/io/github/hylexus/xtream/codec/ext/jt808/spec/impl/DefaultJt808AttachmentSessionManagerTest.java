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

package io.github.hylexus.xtream.codec.ext.jt808.spec.impl;

import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ProtocolVersion;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestHeader;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ServerType;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Session;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamExchange;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamInbound;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamResponse;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamSessionEventListener;
import org.junit.jupiter.api.Test;
import reactor.netty.NettyOutbound;

import java.net.InetAddress;
import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

/**
 * @author Codex (AI)
 */
class DefaultJt808AttachmentSessionManagerTest {

    private static final InetSocketAddress REMOTE_ADDRESS =
            new InetSocketAddress(InetAddress.getLoopbackAddress(), 9000);

    private static Jt808Request request(Jt808RequestHeader header) {
        final String terminalId = header.terminalId();
        final Jt808Request request = mock(Jt808Request.class);
        lenient().when(request.header()).thenReturn(header);
        lenient().when(request.terminalId()).thenReturn(terminalId);
        lenient().when(request.type()).thenReturn(XtreamInbound.Type.UDP);
        return request;
    }

    private static Jt808RequestHeader header(Jt808ProtocolVersion version, String terminalId) {
        final Jt808RequestHeader header = mock(Jt808RequestHeader.class);
        lenient().when(header.version()).thenReturn(version);
        lenient().when(header.terminalId()).thenReturn(terminalId);
        return header;
    }

    private static XtreamExchange exchange(XtreamResponse response, Jt808Request request) {
        final XtreamExchange exchange = mock(XtreamExchange.class);
        lenient().when(exchange.request()).thenReturn(request);
        lenient().when(exchange.response()).thenReturn(response);
        return exchange;
    }

    private static XtreamResponse udpResponse() {
        final XtreamResponse response = mock(XtreamResponse.class);
        lenient().when(response.type()).thenReturn(XtreamInbound.Type.UDP);
        lenient().when(response.outbound()).thenReturn(mock(NettyOutbound.class));
        lenient().when(response.remoteAddress()).thenReturn(REMOTE_ADDRESS);
        return response;
    }

    @Test
    void createdSessionHasAttachmentServerRole() {
        final var manager = new DefaultJt808AttachmentSessionManager(false, null, ignored -> "s1");
        final var header = header(Jt808ProtocolVersion.VERSION_2013, "012345678901");
        final var exchange = exchange(udpResponse(), request(header));

        final Jt808Session session = manager.createSession("s1", exchange).block();

        assertEquals(Jt808ServerType.ATTACHMENT_SERVER, session.role());
        assertEquals("012345678901", session.terminalId());
        assertEquals(Jt808ProtocolVersion.VERSION_2013, session.protocolVersion());
        assertEquals(XtreamInbound.Type.UDP, session.type());
        assertEquals(REMOTE_ADDRESS, session.remoteAddress());
        assertFalse(session.verified());
    }

    @Test
    void createdSessionIsCountedAndReachable() {
        final var manager = new DefaultJt808AttachmentSessionManager(false, null, ignored -> "s1");
        final var header = header(Jt808ProtocolVersion.VERSION_2019, "099900000001");
        final var exchange = exchange(udpResponse(), request(header));

        final Jt808Session created = manager.createSession("s1", exchange).block();

        assertEquals(1L, manager.count());
        assertEquals(1L, manager.countUdp());
        assertEquals(0L, manager.countTcp());
        assertSame(created, manager.getSessionById("s1").block());
    }

    @Test
    void closeByIdRemovesSessionAndDecrementsCount() {
        final var manager = new DefaultJt808AttachmentSessionManager(false, null, ignored -> "s1");
        final var header = header(Jt808ProtocolVersion.VERSION_2013, "099900000001");
        final var exchange = exchange(udpResponse(), request(header));
        manager.createSession("s1", exchange).block();

        manager.closeSessionById("s1", XtreamSessionEventListener.DefaultSessionCloseReason.EXPIRED);

        assertEquals(0L, manager.count());
        assertEquals(0L, manager.countUdp());
        assertNull(manager.getSessionById("s1").block());
    }
}
