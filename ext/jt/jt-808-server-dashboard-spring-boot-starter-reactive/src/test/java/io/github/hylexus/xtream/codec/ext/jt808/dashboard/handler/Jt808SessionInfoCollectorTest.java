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

import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808AttachmentSessionManager;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ProtocolVersion;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ServerType;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Session;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808SessionManager;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.Jt808ServerSimpleMetricsHolder;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.SimpleTypes;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamInbound;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamSessionEventListener;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEventPublisher;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Codex (AI)
 */
class Jt808SessionInfoCollectorTest {

    private static final InetSocketAddress ADDR =
            new InetSocketAddress(InetAddress.getLoopbackAddress(), 9000);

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

    private static Jt808Session session(XtreamInbound.Type type, Jt808ServerType role) {
        final var session = mock(Jt808Session.class);
        lenient().when(session.id()).thenReturn("s1");
        lenient().when(session.terminalId()).thenReturn("012345678901");
        lenient().when(session.type()).thenReturn(type);
        lenient().when(session.role()).thenReturn(role);
        lenient().when(session.protocolVersion()).thenReturn(Jt808ProtocolVersion.VERSION_2013);
        lenient().when(session.remoteAddress()).thenReturn(ADDR);
        lenient().when(session.creationTime()).thenReturn(Instant.now());
        return session;
    }

    private static Jt808SessionInfoCollector collector(Jt808ServerSimpleMetricsHolder holder,
                                                        Jt808SessionManager sessionManager,
                                                        Jt808AttachmentSessionManager attachmentManager) {
        final var publisher = mock(XtreamEventPublisher.class);
        return new Jt808SessionInfoCollector(holder, sessionManager, attachmentManager, publisher);
    }

    @Test
    void tcpInstructionSessionCreationUpdatesTcpCount() {
        final var holder = emptyHolder();
        final var sessionManager = mock(Jt808SessionManager.class);
        when(sessionManager.countTcp()).thenReturn(1L);
        final var collector = collector(holder, sessionManager, mock(Jt808AttachmentSessionManager.class));

        collector.afterSessionCreate(session(XtreamInbound.Type.TCP, Jt808ServerType.INSTRUCTION_SERVER));

        assertEquals(1L, holder.getTcpInstructionSession().getCurrent());
    }

    @Test
    void udpInstructionSessionCreationUpdatesUdpCount() {
        final var holder = emptyHolder();
        final var sessionManager = mock(Jt808SessionManager.class);
        when(sessionManager.countUdp()).thenReturn(2L);
        final var collector = collector(holder, sessionManager, mock(Jt808AttachmentSessionManager.class));

        collector.afterSessionCreate(session(XtreamInbound.Type.UDP, Jt808ServerType.INSTRUCTION_SERVER));

        assertEquals(2L, holder.getUdpInstructionSession().getCurrent());
    }

    @Test
    void tcpAttachmentSessionCreationUpdatesAttachmentTcpCount() {
        final var holder = emptyHolder();
        final var attachmentManager = mock(Jt808AttachmentSessionManager.class);
        when(attachmentManager.countTcp()).thenReturn(3L);
        final var collector = collector(holder, mock(Jt808SessionManager.class), attachmentManager);

        collector.afterSessionCreate(session(XtreamInbound.Type.TCP, Jt808ServerType.ATTACHMENT_SERVER));

        assertEquals(3L, holder.getTcpAttachmentSession().getCurrent());
    }

    @Test
    void sessionCloseAlsoUpdatesCount() {
        final var holder = emptyHolder();
        final var sessionManager = mock(Jt808SessionManager.class);
        when(sessionManager.countTcp()).thenReturn(0L);
        final var collector = collector(holder, sessionManager, mock(Jt808AttachmentSessionManager.class));

        collector.beforeSessionClose(
                session(XtreamInbound.Type.TCP, Jt808ServerType.INSTRUCTION_SERVER),
                XtreamSessionEventListener.DefaultSessionCloseReason.EXPIRED
        );

        assertEquals(0L, holder.getTcpInstructionSession().getCurrent());
    }

    @Test
    void maxIsTrackedAcrossMultipleCreations() {
        final var holder = emptyHolder();
        final var sessionManager = mock(Jt808SessionManager.class);
        when(sessionManager.countTcp()).thenReturn(5L).thenReturn(3L);
        final var collector = collector(holder, sessionManager, mock(Jt808AttachmentSessionManager.class));

        // 第一次创建：count=5
        collector.afterSessionCreate(session(XtreamInbound.Type.TCP, Jt808ServerType.INSTRUCTION_SERVER));
        // 第二次关闭：count=3，max 应保留 5
        collector.beforeSessionClose(
                session(XtreamInbound.Type.TCP, Jt808ServerType.INSTRUCTION_SERVER),
                XtreamSessionEventListener.DefaultSessionCloseReason.EXPIRED
        );

        assertEquals(3L, holder.getTcpInstructionSession().getCurrent());
        assertEquals(5L, holder.getTcpInstructionSession().getMax());
    }
}
