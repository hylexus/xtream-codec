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


package io.github.hylexus.xtream.codec.ext.jt808.dashboard.controller;

import io.github.hylexus.xtream.codec.base.web.exception.XtreamHttpException;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.dto.Jt808SessionQueryDto;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.Jt808DashboardSimpleValues.Jt808DashboardSessionCloseReason;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.vo.Jt808SessionVo;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808AttachmentSessionManager;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ProtocolVersion;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ServerType;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Session;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808SessionManager;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamInbound;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BuiltinJt808DashboardSessionControllerTest {
    private static final Duration TIMEOUT = Duration.ofSeconds(2);
    private static final Jt808ProtocolVersion V2019 = Jt808ProtocolVersion.VERSION_2019;
    private static final Jt808ProtocolVersion V2013 = Jt808ProtocolVersion.VERSION_2013;
    private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant LAST_COMMUNICATION = CREATED_AT.plusSeconds(15);

    private final Jt808SessionManager instruction = mock(Jt808SessionManager.class, CALLS_REAL_METHODS);
    private final Jt808AttachmentSessionManager attachment = mock(Jt808AttachmentSessionManager.class, CALLS_REAL_METHODS);
    private final BuiltinJt808DashboardSessionController controller = new BuiltinJt808DashboardSessionController(instruction, attachment);

    @Test
    void filtersBeforePagingAndUsesOnlyTheSelectedManager() throws UnknownHostException {
        final var byTerminal = session("first", "013912344323", V2019, XtreamInbound.Type.TCP);
        final var byId = session("SESSION-0139", "019912344323", V2019, XtreamInbound.Type.TCP);
        final var wrongVersion = session("wrong-version", "013900000001", V2013, XtreamInbound.Type.TCP);
        final var wrongTransport = session("wrong-transport", "013900000002", V2019, XtreamInbound.Type.UDP);
        final var unrelated = session("unrelated", "014000000001", V2019, XtreamInbound.Type.TCP);
        final var sameId = session("SESSION-0139", "012345678901", V2019, XtreamInbound.Type.TCP);
        when(byTerminal.creationTime()).thenReturn(CREATED_AT.plusSeconds(1));
        when(byId.role()).thenReturn(Jt808ServerType.INSTRUCTION_SERVER);
        when(sameId.role()).thenReturn(Jt808ServerType.ATTACHMENT_SERVER);
        when(byId.remoteAddress()).thenReturn(new InetSocketAddress(InetAddress.getByAddress(new byte[]{(byte) 192, 0, 2, 10}), 3001));
        when(sameId.remoteAddress()).thenReturn(InetSocketAddress.createUnresolved("terminal.invalid", 3002));
        when(instruction.list()).thenAnswer(ignored -> Stream.of(byId, wrongTransport, wrongVersion, unrelated, byTerminal));
        when(attachment.list()).thenAnswer(ignored -> Stream.of(sameId));

        final var query = new Jt808SessionQueryDto().setKeyword(" 0139 ").setProtocolVersion(V2019).setProtocolType(XtreamInbound.Type.TCP);
        query.setPageSize(1);
        query.setPageNumber(1);
        final var first = controller.instructionSessionList(query);
        assertEquals(2, first.getTotal());
        assertEquals("first", first.getData().getFirst().getId());

        query.setPageNumber(2);
        final var second = controller.instructionSessionList(query);
        assertEquals(2, second.getTotal());
        assertEquals(1, second.getData().size());
        final var selected = second.getData().getFirst();
        assertEquals("SESSION-0139", selected.getId());
        assertEquals("192.0.2.10", selected.getRemoteIp());
        assertEquals(3001, selected.getRemotePort());
        assertEquals(Jt808ServerType.INSTRUCTION_SERVER, selected.getServerType());
        assertEquals(CREATED_AT, selected.getCreationTime());
        assertEquals(LAST_COMMUNICATION, selected.getLastCommunicateTime());

        query.setKeyword(" session-0139 ");
        query.setPageNumber(1);
        final var attachments = controller.attachmentSessionList(query);
        assertEquals(1, attachments.getTotal());
        final var attachmentSession = attachments.getData().getFirst();
        assertEquals("012345678901", attachmentSession.getTerminalId());
        assertEquals(Jt808ServerType.ATTACHMENT_SERVER, attachmentSession.getServerType());
        assertNull(attachmentSession.getRemoteIp());
        assertEquals(3002, attachmentSession.getRemotePort());

        query.setKeyword("missing");
        final var empty = controller.instructionSessionList(query);
        assertEquals(0, empty.getTotal());
        assertTrue(empty.getData().isEmpty());
    }

    @Test
    void bothManagersDefaultToNewestFirstThenSessionIdAndCountWithoutScanning() {
        final var first = session("c", "01", V2019, XtreamInbound.Type.TCP);
        final var second = session("a", "02", V2019, XtreamInbound.Type.TCP);
        final var third = session("b", "02", V2019, XtreamInbound.Type.UDP);
        when(third.creationTime()).thenReturn(CREATED_AT.plusSeconds(1));
        when(this.instruction.count()).thenReturn(3L);
        when(this.attachment.count()).thenReturn(3L);
        when(this.instruction.list()).thenAnswer(ignored -> Stream.of(third, first, second));
        when(this.attachment.list()).thenAnswer(ignored -> Stream.of(third, first, second));

        final var query = new Jt808SessionQueryDto().setKeyword("  ");
        final var expected = List.of("b", "a", "c");
        assertEquals(expected, this.controller.instructionSessionList(query).getData().stream().map(Jt808SessionVo::getId).toList());
        assertEquals(expected, this.controller.attachmentSessionList(query).getData().stream().map(Jt808SessionVo::getId).toList());
        verify(this.instruction).list();
        verify(this.attachment).list();

        query.setSortBy("terminalId").setSortDirection("desc");
        assertEquals(List.of("a", "b", "c"), this.controller.attachmentSessionList(query).getData().stream().map(Jt808SessionVo::getId).toList());
        query.setSortBy("id");
        assertEquals(List.of("c", "b", "a"), this.controller.instructionSessionList(query).getData().stream().map(Jt808SessionVo::getId).toList());
    }

    @Test
    void rejectsUnknownSortOptionsBeforeCounting() {
        final var invalidColumn = new Jt808SessionQueryDto().setSortBy("remoteIp");
        final var invalidDirection = new Jt808SessionQueryDto().setSortDirection("unknown");
        assertEquals(400, assertThrows(XtreamHttpException.class, () -> this.controller.instructionSessionList(invalidColumn)).getStatus());
        assertEquals(400, assertThrows(XtreamHttpException.class, () -> this.controller.attachmentSessionList(invalidDirection)).getStatus());
        verifyNoInteractions(this.instruction, this.attachment);
    }

    @Test
    void sortsMatchingSessionsBeforePagingAndConvertsOnlyTheRequestedPage() {
        final var older = session("b", "01", V2019, XtreamInbound.Type.TCP);
        final var newer = session("a", "02", V2019, XtreamInbound.Type.TCP);
        final var excluded = session("c", "03", V2019, XtreamInbound.Type.UDP);
        when(newer.creationTime()).thenReturn(CREATED_AT.plusSeconds(1));
        when(this.instruction.list()).thenAnswer(ignored -> Stream.of(older, excluded, newer));
        final var query = new Jt808SessionQueryDto().setProtocolType(XtreamInbound.Type.TCP).setSortBy("creationTime").setSortDirection("desc");
        query.setPageNumber(2).setPageSize(1);
        final var result = this.controller.instructionSessionList(query);
        assertEquals(2, result.getTotal());
        assertEquals("b", result.getData().getFirst().getId());
        verify(newer, never()).lastCommunicateTime();
        verify(excluded, never()).lastCommunicateTime();
    }

    @Test
    void sortsAndDisplaysTheSameCommunicationTimeEvenWhenItChanges() {
        final var older = session("c", "01", V2019, XtreamInbound.Type.TCP);
        final var newer = session("b", "02", V2019, XtreamInbound.Type.TCP);
        final var tied = session("a", "03", V2019, XtreamInbound.Type.TCP);
        final var excluded = session("d", "04", V2013, XtreamInbound.Type.TCP);
        when(older.lastCommunicateTime()).thenReturn(CREATED_AT, LAST_COMMUNICATION.plusSeconds(1));
        when(this.attachment.list()).thenAnswer(ignored -> Stream.of(older, newer, excluded, tied));
        final var query = new Jt808SessionQueryDto().setProtocolVersion(V2019).setSortBy("lastCommunicateTime").setSortDirection("desc");
        final var result = this.controller.attachmentSessionList(query);
        assertEquals(3, result.getTotal());
        assertEquals(List.of("a", "b", "c"), result.getData().stream().map(Jt808SessionVo::getId).toList());
        assertEquals(CREATED_AT, result.getData().getLast().getLastCommunicateTime());
        verify(older).lastCommunicateTime();
        verify(newer).lastCommunicateTime();
        verify(tied).lastCommunicateTime();
        verify(excluded, never()).lastCommunicateTime();

        query.setSortDirection("asc").setPageSize(1).setPageNumber(3);
        assertEquals("c", this.controller.attachmentSessionList(query).getData().getFirst().getId());
        query.setPageNumber(Integer.MAX_VALUE).setPageSize(100);
        final var beyond = this.controller.attachmentSessionList(query);
        assertEquals(3, beyond.getTotal());
        assertTrue(beyond.getData().isEmpty());
    }

    @Test
    void disconnectsTheTargetManagerEvenWhenIdsOverlap() {
        final String id = "shared-id";
        final String clientIp = "192.0.2.20";
        final var reason = new Jt808DashboardSessionCloseReason("ClosedByDashboardApi", clientIp);
        when(instruction.getSessionById(id)).thenReturn(Mono.just(mock(Jt808Session.class)));
        when(attachment.getSessionById(id)).thenReturn(Mono.just(mock(Jt808Session.class)));
        when(attachment.closeSessionById(id, reason)).thenReturn(true);
        when(instruction.closeSessionById(id, reason)).thenReturn(false);

        assertEquals(Map.of("closed", true), controller.deleteAttachmentSession(id, clientIp).block(TIMEOUT));
        verifyNoInteractions(instruction);
        verify(attachment).closeSessionById(id, reason);

        assertEquals(Map.of("closed", false), controller.deleteInstructionSession(id, clientIp).block(TIMEOUT));
        verify(instruction).closeSessionById(id, reason);
    }

    @Test
    void returnsNotFoundWithoutClosingTheOtherManagersSession() {
        when(attachment.getSessionById("missing")).thenReturn(Mono.empty());

        final var failure = assertThrows(XtreamHttpException.class,
                () -> controller.deleteAttachmentSession("missing", "192.0.2.20").block(TIMEOUT));
        assertEquals(404, failure.getStatus());
        assertTrue(failure.getDetail().contains("missing"));
        verify(attachment, never()).closeSessionById(anyString(), any());
        verifyNoInteractions(instruction);
    }

    private static Jt808Session session(String id, String terminal, Jt808ProtocolVersion version, XtreamInbound.Type type) {
        final var session = mock(Jt808Session.class);
        when(session.id()).thenReturn(id);
        when(session.terminalId()).thenReturn(terminal);
        when(session.protocolVersion()).thenReturn(version);
        when(session.type()).thenReturn(type);
        when(session.remoteAddress()).thenReturn(InetSocketAddress.createUnresolved("terminal.invalid", 1234));
        when(session.creationTime()).thenReturn(CREATED_AT);
        when(session.lastCommunicateTime()).thenReturn(LAST_COMMUNICATION);
        return session;
    }
}
