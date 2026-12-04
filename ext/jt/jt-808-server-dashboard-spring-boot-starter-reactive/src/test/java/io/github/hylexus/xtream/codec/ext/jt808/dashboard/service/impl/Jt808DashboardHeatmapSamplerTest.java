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

import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.Jt808ServerSimpleMetricsHolder;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.SimpleTypes;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808AttachmentSessionManager;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808SessionManager;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class Jt808DashboardHeatmapSamplerTest {
    private static final Instant HOUR = Instant.parse("2026-11-25T02:00:00Z");

    @Test
    void aggregatesEveryChannelAndResumesAfterASampleFails() {
        final var instruction = mock(Jt808SessionManager.class);
        final var attachment = mock(Jt808AttachmentSessionManager.class);
        final var clock = mock(Clock.class);
        final var metrics = new Jt808ServerSimpleMetricsHolder(
                new SimpleTypes.SessionInfo(), new SimpleTypes.SessionInfo(),
                new SimpleTypes.SessionInfo(), new SimpleTypes.SessionInfo(),
                requestInfo(100), requestInfo(200), requestInfo(300), requestInfo(400));
        when(instruction.countTcp()).thenReturn(1L).thenThrow(new IllegalStateException("一次采样失败")).thenReturn(2L);
        when(instruction.countUdp()).thenReturn(2L, 3L);
        when(attachment.countTcp()).thenReturn(4L, 5L);
        when(attachment.countUdp()).thenReturn(8L, 9L);

        try (var sampler = new Jt808DashboardHeatmapSampler(metrics, instruction, attachment, clock)) {
            when(clock.instant()).thenReturn(HOUR);
            sampler.sample();
            final var baseline = sampler.snapshot().buckets().getLast();
            assertNull(baseline.requestCount());
            assertEquals(15L, baseline.peakOnlineSessions());

            metrics.getTcpInstructionRequest().total().add(1);
            metrics.getTcpAttachmentRequest().total().add(2);
            metrics.getUdpInstructionRequest().total().add(4);
            metrics.getUdpAttachmentRequest().total().add(8);
            when(clock.instant()).thenReturn(HOUR.plusSeconds(5));
            sampler.sample();
            assertNull(sampler.snapshot().buckets().getLast().requestCount());

            when(clock.instant()).thenReturn(HOUR.plusSeconds(10));
            sampler.sample();
            final var recovered = sampler.snapshot().buckets().getLast();
            assertEquals(15L, recovered.requestCount());
            assertEquals(19L, recovered.peakOnlineSessions());
        }
    }

    private static SimpleTypes.RequestInfo requestInfo(long initialCount) {
        final var total = new LongAdder();
        total.add(initialCount);
        return new SimpleTypes.RequestInfo(total, new ConcurrentHashMap<>());
    }
}
