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

package io.github.hylexus.xtream.codec.ext.jt808.dashboard.handler;

import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808MessageDescriptionRegistry;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestHeader;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ServerType;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.Jt808ServerSimpleMetricsHolder;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.SimpleTypes;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamInbound;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import reactor.netty.NettyInbound;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Codex (AI)
 */
class RequestInfoCollectorTest {

    private static Jt808ServerSimpleMetricsHolder emptyHolder() {
        return new Jt808ServerSimpleMetricsHolder(
                new SimpleTypes.SessionInfo(), new SimpleTypes.SessionInfo(),
                new SimpleTypes.SessionInfo(), new SimpleTypes.SessionInfo(),
                new SimpleTypes.RequestInfo(new LongAdder(), new ConcurrentHashMap<>()),
                new SimpleTypes.RequestInfo(new LongAdder(), new ConcurrentHashMap<>()),
                new SimpleTypes.RequestInfo(new LongAdder(), new ConcurrentHashMap<>()),
                new SimpleTypes.RequestInfo(new LongAdder(), new ConcurrentHashMap<>())
        );
    }

    private static Jt808Request request(XtreamInbound.Type type, Jt808ServerType serverType, int messageId) {
        final Jt808RequestHeader header = mock(Jt808RequestHeader.class);
        lenient().when(header.messageId()).thenReturn(messageId);
        final Jt808Request request = mock(Jt808Request.class);
        lenient().when(request.type()).thenReturn(type);
        lenient().when(request.serverType()).thenReturn(serverType);
        lenient().when(request.header()).thenReturn(header);
        return request;
    }

    @Test
    void tcpInstructionRequestIncrementsCorrectBucket() {
        final var holder = emptyHolder();
        final var registry = mock(Jt808MessageDescriptionRegistry.class);
        when(registry.getDescription(0x0100)).thenReturn("终端注册");
        final var collector = new RequestInfoCollector(holder, registry);

        collector.afterRequestDecoded(mock(NettyInbound.class), Unpooled.EMPTY_BUFFER,
                request(XtreamInbound.Type.TCP, Jt808ServerType.INSTRUCTION_SERVER, 0x0100));

        assertEquals(1L, holder.getTcpInstructionRequest().total().longValue());
        final var detail = holder.getTcpInstructionRequest().details().get("message_" + 0x0100);
        assertNotNull(detail);
        assertEquals(1L, detail.count().longValue());
        assertEquals("终端注册", detail.desc());
    }

    @Test
    void udpInstructionRequestIncrementsCorrectBucket() {
        final var holder = emptyHolder();
        final var collector = new RequestInfoCollector(holder, mock(Jt808MessageDescriptionRegistry.class));

        collector.afterRequestDecoded(mock(NettyInbound.class), Unpooled.EMPTY_BUFFER,
                request(XtreamInbound.Type.UDP, Jt808ServerType.INSTRUCTION_SERVER, 0x0200));

        assertEquals(1L, holder.getUdpInstructionRequest().total().longValue());
    }

    @Test
    void tcpAttachmentRequestIncrementsCorrectBucket() {
        final var holder = emptyHolder();
        final var collector = new RequestInfoCollector(holder, mock(Jt808MessageDescriptionRegistry.class));

        collector.afterRequestDecoded(mock(NettyInbound.class), Unpooled.EMPTY_BUFFER,
                request(XtreamInbound.Type.TCP, Jt808ServerType.ATTACHMENT_SERVER, 0x1210));

        assertEquals(1L, holder.getTcpAttachmentRequest().total().longValue());
    }

    @Test
    void unknownMessageIdGetsFallbackDescription() {
        final var holder = emptyHolder();
        final var registry = mock(Jt808MessageDescriptionRegistry.class);
        when(registry.getDescription(0x9999)).thenReturn(null);
        final var collector = new RequestInfoCollector(holder, registry);

        collector.afterRequestDecoded(mock(NettyInbound.class), Unpooled.EMPTY_BUFFER,
                request(XtreamInbound.Type.TCP, Jt808ServerType.INSTRUCTION_SERVER, 0x9999));

        final var detail = holder.getTcpInstructionRequest().details().get("message_" + 0x9999);
        assertNotNull(detail);
        assertEquals("Unknown", detail.desc());
    }

    @Test
    void repeatedRequestsForSameMessageIdIncrementSameDetail() {
        final var holder = emptyHolder();
        final var registry = mock(Jt808MessageDescriptionRegistry.class);
        when(registry.getDescription(0x0200)).thenReturn("定位数据上报");
        final var collector = new RequestInfoCollector(holder, registry);
        final var req = request(XtreamInbound.Type.TCP, Jt808ServerType.INSTRUCTION_SERVER, 0x0200);

        collector.afterRequestDecoded(mock(NettyInbound.class), Unpooled.EMPTY_BUFFER, req);
        collector.afterRequestDecoded(mock(NettyInbound.class), Unpooled.EMPTY_BUFFER, req);
        collector.afterRequestDecoded(mock(NettyInbound.class), Unpooled.EMPTY_BUFFER, req);

        assertEquals(3L, holder.getTcpInstructionRequest().total().longValue());
        assertEquals(3L, holder.getTcpInstructionRequest().details().get("message_" + 0x0200).count().longValue());
    }
}
