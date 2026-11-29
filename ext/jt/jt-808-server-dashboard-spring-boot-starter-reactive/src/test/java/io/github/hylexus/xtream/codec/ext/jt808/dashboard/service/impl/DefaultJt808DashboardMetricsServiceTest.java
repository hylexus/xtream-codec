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

import io.github.hylexus.xtream.codec.ext.jt808.boot.properties.XtreamJt808ServerProperties;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.actuate.request.DefaultJt808DashboardErrorStore;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.Jt808ServerSimpleMetricsHolder;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.SimpleTypes;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.vo.SimpleMetricsVo;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEventPublisher;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DefaultJt808DashboardMetricsServiceTest {
    private final ThreadMXBean threadBean = mock(ThreadMXBean.class);
    private final DefaultJt808DashboardMetricsService service = new DefaultJt808DashboardMetricsService(
            new XtreamJt808ServerProperties(),
            mock(XtreamEventPublisher.class),
            mock(Jt808ServerSimpleMetricsHolder.class),
            new DefaultJt808DashboardErrorStore());

    @Test
    void basicMetricsCountEveryStateFromOneSnapshot() {
        final long[] ids = {1, 2, 3, 4};
        final ThreadInfo runnable = mock(ThreadInfo.class);
        final ThreadInfo waiting = mock(ThreadInfo.class);
        when(runnable.getThreadState()).thenReturn(Thread.State.RUNNABLE);
        when(waiting.getThreadState()).thenReturn(Thread.State.WAITING);
        when(this.threadBean.getAllThreadIds()).thenReturn(ids);
        when(this.threadBean.getThreadInfo(ids)).thenReturn(new ThreadInfo[]{runnable, waiting, null, waiting});
        when(this.threadBean.getPeakThreadCount()).thenReturn(5);
        when(this.threadBean.getDaemonThreadCount()).thenReturn(2);
        when(this.threadBean.getThreadCount()).thenReturn(3);
        when(this.threadBean.getTotalStartedThreadCount()).thenReturn(10L);

        try (final var managementFactory = mockStatic(ManagementFactory.class)) {
            managementFactory.when(ManagementFactory::getThreadMXBean).thenReturn(this.threadBean);
            final var event = this.service.getBasicMetrics(Duration.ofSeconds(5)).blockFirst(Duration.ofSeconds(5));
            final var metrics = (SimpleMetricsVo) ((SimpleTypes.TimeSeries<?>) event.data()).value();
            assertThat(metrics.threads()).isEqualTo(new SimpleTypes.SimpleJvmThreadMetrics(5, 2, 3, 10, Map.of(
                    "NEW", 0L,
                    "RUNNABLE", 1L,
                    "BLOCKED", 0L,
                    "WAITING", 2L,
                    "TIMED_WAITING", 0L,
                    "TERMINATED", 0L
            )));
            verify(this.threadBean).getAllThreadIds();
            verify(this.threadBean).getThreadInfo(ids);
        }
    }

    @Test
    void threadDumpStateTotalsReuseTheDumpSnapshot() {
        final ThreadInfo currentThread = ManagementFactory.getThreadMXBean().getThreadInfo(Thread.currentThread().threadId());
        when(this.threadBean.dumpAllThreads(true, true)).thenReturn(new ThreadInfo[]{currentThread});

        try (final var managementFactory = mockStatic(ManagementFactory.class)) {
            managementFactory.when(ManagementFactory::getThreadMXBean).thenReturn(this.threadBean);
            final var events = this.service.getThreadDumpMetrics(Duration.ofSeconds(5)).take(2).collectList().block(Duration.ofSeconds(5));
            assertThat(events).hasSize(2);
            assertThat(events.getFirst().event()).isEqualTo("dumpInfo");
            final var stateEvent = events.getLast();
            assertThat(stateEvent.event()).isEqualTo("stateInfo");
            final var metrics = (SimpleTypes.SimpleJvmThreadMetrics) ((SimpleTypes.TimeSeries<?>) stateEvent.data()).value();
            assertThat(metrics.states()).hasSize(Thread.State.values().length);
            assertThat(metrics.states()).containsEntry(currentThread.getThreadState().name(), 1L);
            assertThat(metrics.states().values()).containsExactlyInAnyOrder(1L, 0L, 0L, 0L, 0L, 0L);
            verify(this.threadBean).dumpAllThreads(true, true);
            verify(this.threadBean, never()).getAllThreadIds();
        }
    }
}
