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


package io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl;

import io.github.hylexus.xtream.codec.base.web.exception.XtreamHttpException;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.dto.LinkDataDto;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.events.Jt808DashboardEventPayloads.SessionCreationInfo;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.events.Jt808DashboardEventType;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEvent;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEventPublisher;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEventSubscriberInfo;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.builtin.DefaultXtreamEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DefaultJt808DashboardEventServiceTest {
    private static final String CLIENT_IP = "192.0.2.20";
    private static final String TERMINAL_ID = "013912344323";
    private static final XtreamEvent.XtreamEventType CREATED = XtreamEvent.DefaultXtreamEventType.AFTER_SESSION_CREATED;
    private static final XtreamEvent.XtreamEventType MERGED = Jt808DashboardEventType.AFTER_SUB_REQUEST_MERGED;

    private final XtreamEventPublisher publisher = mock(XtreamEventPublisher.class);
    private final DefaultJt808DashboardEventService service = new DefaultJt808DashboardEventService(publisher);

    @Test
    void filtersTerminalMapsSseAndPropagatesCancellation() {
        final var cancelled = new AtomicBoolean();
        final var payload = eventPayload(TERMINAL_ID);
        when(publisher.subscribe(any())).thenReturn(Flux.<XtreamEvent>just(
                DefaultXtreamEvent.of(CREATED, eventPayload("013912344324")),
                DefaultXtreamEvent.of(CREATED, "没有终端标识"),
                DefaultXtreamEvent.of(CREATED, payload)
        ).concatWith(Flux.never()).doOnCancel(() -> cancelled.set(true)));

        final var dto = new LinkDataDto().setTerminalId(TERMINAL_ID).setEventCodes(Set.of(CREATED.code(), MERGED.code()));
        final var received = new ArrayList<ServerSentEvent<Object>>();
        final var subscription = service.linkData(CLIENT_IP, dto).subscribe(received::add);
        try {
            final var capture = ArgumentCaptor.forClass(XtreamEventSubscriberInfo.class);
            verify(publisher).subscribe(capture.capture());
            assertEquals(Set.of(CREATED, MERGED), capture.getValue().interestedEvents());
            assertEquals(Map.of("clientIp", CLIENT_IP, "source", "DashboardApi"), capture.getValue().metadata());
            assertEquals(1, received.size());
            assertEquals(Integer.toString(CREATED.code()), received.getFirst().event());
            assertEquals(CREATED.description(), received.getFirst().comment());
            assertSame(payload, received.getFirst().data());
        } finally {
            subscription.dispose();
        }
        assertTrue(cancelled.get());
    }

    @Test
    void subscribesToAllTypesWhenCodesAreAbsent() {
        when(publisher.subscribe(any())).thenReturn(Flux.empty());

        service.linkData(CLIENT_IP, new LinkDataDto().setTerminalId(TERMINAL_ID)).subscribe();

        final var capture = ArgumentCaptor.forClass(XtreamEventSubscriberInfo.class);
        verify(publisher).subscribe(capture.capture());
        assertEquals(Set.of(XtreamEvent.XtreamEventType.ALL), capture.getValue().interestedEvents());
    }

    @Test
    void rejectsInvalidCodeBeforeSubscribing() {
        final var dto = new LinkDataDto().setTerminalId(TERMINAL_ID).setEventCodes(Set.of(CREATED.code(), 12345));

        final var failure = assertThrows(XtreamHttpException.class, () -> service.linkData(CLIENT_IP, dto));

        assertEquals(400, failure.getStatus());
        assertTrue(failure.getDetail().contains("12345"));
        verifyNoInteractions(publisher);
    }

    private static SessionCreationInfo eventPayload(String terminalId) {
        return new SessionCreationInfo("session-id", terminalId, "2019", "TCP", "192.0.2.1:1234", Instant.EPOCH);
    }
}
