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

package io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking;

import io.github.hylexus.xtream.codec.ext.jt808.boot.properties.XtreamJt808ServerProperties;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.location.AlarmIdentifier;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.location.LocationItem0x64;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.request.BuiltinMessage0200;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.response.ServerCommonReplyMessage;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.Jt808CommandSender;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestEntity;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestHeader;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Session;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.handler.LocationMessageHandlerQuickStartWithStorage;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.service.LocationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LocationMessageHandlerTest {
    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void acknowledgesLocationWhileAlarmCommandWriteIsPending() {
        final Sinks.Empty<Void> pending = Sinks.empty();
        this.assertLocationAcknowledged(pending.asMono());
        assertThat(pending.currentSubscriberCount()).isEqualTo(1);
        assertThat(pending.tryEmitEmpty()).isEqualTo(Sinks.EmitResult.OK);
    }

    @Test
    void acknowledgesLocationIfAlarmCommandWriteFails() {
        this.assertLocationAcknowledged(Mono.error(new IllegalStateException("模拟附件指令写入失败")));
    }

    private void assertLocationAcknowledged(Mono<Void> commandWrite) {
        final Jt808CommandSender sender = mock(Jt808CommandSender.class);
        final Jt808Session session = mock(Jt808Session.class);
        when(session.id()).thenReturn("demo-session");
        when(session.terminalId()).thenReturn("013912344329");
        when(sender.sendObject(eq("demo-session"), any())).thenReturn(commandWrite);

        final Jt808RequestHeader header = mock(Jt808RequestHeader.class);
        when(header.messageId()).thenReturn(0x0200);
        when(header.flowId()).thenReturn(42);
        final Jt808Request request = mock(Jt808Request.class);
        when(request.header()).thenReturn(header);
        final var alarm = new LocationItem0x64().setAlarmIdentifier(new AlarmIdentifier());
        final var location = new BuiltinMessage0200().setExtraItems(Map.of((short) 0x64, alarm));
        final var handler = new LocationMessageHandlerQuickStartWithStorage(
                new LocationService(new XtreamJt808ServerProperties(), sender, "127.0.0.1"));

        final ServerCommonReplyMessage reply = handler.processMessage0200V2019(session, new Jt808RequestEntity<>(request, location));
        assertThat(reply).isNotNull();
        assertThat(reply.getClientMessageId()).isEqualTo(0x0200);
        assertThat(reply.getClientFlowId()).isEqualTo(42);
        assertThat(reply.getResult()).isZero();
    }

    @Test
    void sendsAlarmCommandOnlyOnceForRepeatedAlarm() {
        final Jt808CommandSender sender = mock(Jt808CommandSender.class);
        when(sender.sendObject(eq("demo-session"), any())).thenReturn(Mono.<Void>empty());
        final LocationService service = new LocationService(new XtreamJt808ServerProperties(), sender, "127.0.0.1");
        final Jt808Session session = this.session();

        service.sendAlarmCommands(session, this.location(1)).block();
        // 终端重复上报同一个报警
        service.sendAlarmCommands(session, this.location(1)).block();
        verify(sender, times(1)).sendObject(eq("demo-session"), any());

        // 序号不同是另一个报警
        service.sendAlarmCommands(session, this.location(2)).block();
        verify(sender, times(2)).sendObject(eq("demo-session"), any());
    }

    @Test
    void sendsAlarmCommandAgainAfterWriteFailure() {
        final Jt808CommandSender sender = mock(Jt808CommandSender.class);
        when(sender.sendObject(eq("demo-session"), any()))
                .thenReturn(Mono.<Void>error(new IllegalStateException("模拟附件指令写入失败")), Mono.<Void>empty());
        final LocationService service = new LocationService(new XtreamJt808ServerProperties(), sender, "127.0.0.1");
        final Jt808Session session = this.session();

        assertThatThrownBy(() -> service.sendAlarmCommands(session, this.location(1)).block()).isInstanceOf(IllegalStateException.class);
        service.sendAlarmCommands(session, this.location(1)).block();
        verify(sender, times(2)).sendObject(eq("demo-session"), any());
    }

    private Jt808Session session() {
        final Jt808Session session = mock(Jt808Session.class);
        when(session.id()).thenReturn("demo-session");
        when(session.terminalId()).thenReturn("013912344329");
        return session;
    }

    private BuiltinMessage0200 location(int sequence) {
        final var identifier = new AlarmIdentifier()
                .setTerminalId("T001").setTime(LocalDateTime.of(2026, 12, 21, 20, 0, 0)).setSequence((short) sequence);
        final var alarm = new LocationItem0x64().setAlarmIdentifier(identifier);
        return new BuiltinMessage0200().setExtraItems(Map.of((short) 0x64, alarm));
    }
}
