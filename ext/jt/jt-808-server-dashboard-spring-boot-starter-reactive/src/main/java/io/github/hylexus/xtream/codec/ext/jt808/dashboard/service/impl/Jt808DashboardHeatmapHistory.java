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

import com.fasterxml.jackson.annotation.JsonFormat;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public final class Jt808DashboardHeatmapHistory {
    static final int SAMPLE_INTERVAL_SECONDS = 5;
    private static final int HISTORY_HOURS = 168;
    private static final int SECONDS_PER_HOUR = 3600;
    private static final ZoneOffset OFFSET = ZoneOffset.ofHours(8);
    private static final Duration MAX_SAMPLE_GAP = Duration.ofSeconds(10);

    private final @Nullable Hour[] hours = new Hour[HISTORY_HOURS];
    private @Nullable Sample previous;

    synchronized void addSample(Instant time, RequestTotals requests, long onlineSessions) {
        final Sample baseline = this.previous;
        if (baseline != null && !time.isAfter(baseline.time())) {
            return;
        }

        final long number = hourNumber(time);
        final Hour current = this.hour(number);
        current.peakOnlineSessions = current.peakOnlineSessions == null
                ? onlineSessions
                : Math.max(current.peakOnlineSessions, onlineSessions);

        if (baseline == null) {
            final boolean partial = !time.equals(hourStart(number).toInstant());
            current.requestPartial = partial;
            current.sessionPartial = partial;
        } else {
            final long previousNumber = hourNumber(baseline.time());
            if (Duration.between(baseline.time(), time).compareTo(MAX_SAMPLE_GAP) > 0) {
                final Hour preceding = this.hours[index(previousNumber)];
                current.requestPartial = true;
                current.sessionPartial = true;
                if (preceding != null && preceding.number == previousNumber) {
                    preceding.requestPartial = true;
                    preceding.sessionPartial = true;
                }
            } else {
                // 跨整点时将差值归入上一小时，新读数同时是下一小时的基线。
                final Hour requestHour = this.hour(previousNumber);
                final long delta = requests.deltaSince(baseline.requests());
                if (delta < 0) {
                    requestHour.requestPartial = true;
                } else {
                    requestHour.requestCount = (requestHour.requestCount == null ? 0 : requestHour.requestCount) + delta;
                }
            }
        }
        this.previous = new Sample(time, requests);
    }

    public synchronized Snapshot snapshot(Instant time) {
        final long sampledHour = this.previous == null ? Long.MIN_VALUE : hourNumber(this.previous.time());
        final boolean stale = this.previous != null && Duration.between(this.previous.time(), time).compareTo(MAX_SAMPLE_GAP) > 0;
        final long currentHour = hourNumber(time);
        final List<Bucket> buckets = new ArrayList<>(HISTORY_HOURS);
        for (long number = currentHour - HISTORY_HOURS + 1; number <= currentHour; number++) {
            final Hour hour = this.hours[index(number)];
            final OffsetDateTime start = hourStart(number);
            if (hour == null || hour.number != number) {
                buckets.add(new Bucket(start, null, null, false, false));
            } else {
                final boolean missingRecentSamples = stale && number == sampledHour;
                buckets.add(new Bucket(start, hour.requestCount, hour.peakOnlineSessions,
                        hour.requestPartial || missingRecentSamples, hour.sessionPartial || missingRecentSamples));
            }
        }
        return new Snapshot(time.atOffset(OFFSET), SAMPLE_INTERVAL_SECONDS, List.copyOf(buckets));
    }

    private Hour hour(long number) {
        final int index = index(number);
        final Hour existing = this.hours[index];
        if (existing != null && existing.number == number) {
            return existing;
        }
        final Hour hour = new Hour(number);
        this.hours[index] = hour;
        return hour;
    }

    private static int index(long number) {
        return Math.floorMod(number, HISTORY_HOURS);
    }

    private static long hourNumber(Instant time) {
        return Math.floorDiv(time.getEpochSecond(), SECONDS_PER_HOUR);
    }

    private static OffsetDateTime hourStart(long number) {
        return Instant.ofEpochSecond(number * SECONDS_PER_HOUR).atOffset(OFFSET);
    }

    record RequestTotals(long tcpInstruction, long tcpAttachment, long udpInstruction, long udpAttachment) {
        long deltaSince(RequestTotals previous) {
            if (tcpInstruction < previous.tcpInstruction || tcpAttachment < previous.tcpAttachment
                    || udpInstruction < previous.udpInstruction || udpAttachment < previous.udpAttachment) {
                return -1;
            }
            return (tcpInstruction - previous.tcpInstruction) + (tcpAttachment - previous.tcpAttachment)
                    + (udpInstruction - previous.udpInstruction) + (udpAttachment - previous.udpAttachment);
        }
    }

    private record Sample(Instant time, RequestTotals requests) {
    }

    private static final class Hour {
        private final long number;
        private @Nullable Long requestCount;
        private @Nullable Long peakOnlineSessions;
        private boolean requestPartial;
        private boolean sessionPartial;

        private Hour(long number) {
            this.number = number;
        }
    }

    public record Snapshot(
            @JsonFormat(pattern = "uuuu-MM-dd'T'HH:mm:ss.SSSXXX", timezone = "GMT+08:00")
            OffsetDateTime snapshotTime,
            int sampleIntervalSeconds,
            List<Bucket> buckets) {
    }

    public record Bucket(
            @JsonFormat(pattern = "uuuu-MM-dd'T'HH:mm:ssXXX", timezone = "GMT+08:00")
            OffsetDateTime startTime,
            @Nullable Long requestCount,
            @Nullable Long peakOnlineSessions,
            boolean requestPartial,
            boolean sessionPartial) {
    }
}
