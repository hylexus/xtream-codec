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
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl.Jt808DashboardHeatmapHistory.RequestTotals;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamSessionManager;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class Jt808DashboardHeatmapSampler implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(Jt808DashboardHeatmapSampler.class);
    private final Jt808DashboardHeatmapHistory history = new Jt808DashboardHeatmapHistory();
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform()
                    .daemon()
                    .name("jt808-dashboard-heatmap")
                    .factory()
    );
    private final Jt808ServerSimpleMetricsHolder metrics;
    private final @Nullable XtreamSessionManager<?> instructionSessions;
    private final @Nullable XtreamSessionManager<?> attachmentSessions;
    private final Clock clock;
    private @Nullable ScheduledFuture<?> samplingTask;

    public Jt808DashboardHeatmapSampler(
            Jt808ServerSimpleMetricsHolder metrics,
            @Nullable XtreamSessionManager<?> instructionSessions,
            @Nullable XtreamSessionManager<?> attachmentSessions,
            Clock clock) {
        this.metrics = metrics;
        this.instructionSessions = instructionSessions;
        this.attachmentSessions = attachmentSessions;
        this.clock = clock;
    }

    public synchronized void start() {
        if (this.samplingTask != null) {
            return;
        }
        this.samplingTask = this.executor.scheduleWithFixedDelay(
                this::sample, 0,
                Jt808DashboardHeatmapHistory.SAMPLE_INTERVAL_SECONDS, TimeUnit.SECONDS
        );
    }

    void sample() {
        try {
            this.history.addSample(
                    this.clock.instant(),
                    new RequestTotals(
                            this.metrics.getTcpInstructionRequest().total().sum(),
                            this.metrics.getTcpAttachmentRequest().total().sum(),
                            this.metrics.getUdpInstructionRequest().total().sum(),
                            this.metrics.getUdpAttachmentRequest().total().sum()
                    ),
                    onlineSessions(this.instructionSessions) + onlineSessions(this.attachmentSessions)
            );
        } catch (RuntimeException error) {
            log.warn("采样 JT/T 808 热力图指标失败", error);
        }
    }

    public Jt808DashboardHeatmapHistory.Snapshot snapshot() {
        return this.history.snapshot(this.clock.instant());
    }

    @Override
    public synchronized void close() {
        if (this.samplingTask != null) {
            this.samplingTask.cancel(true);
            this.samplingTask = null;
        }
        this.executor.shutdown();
    }

    private static long onlineSessions(@Nullable XtreamSessionManager<?> manager) {
        return manager == null ? 0 : manager.countTcp() + manager.countUdp();
    }
}
