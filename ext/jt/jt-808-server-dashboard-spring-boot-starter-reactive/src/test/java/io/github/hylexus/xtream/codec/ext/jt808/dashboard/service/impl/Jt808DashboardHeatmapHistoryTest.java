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

import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class Jt808DashboardHeatmapHistoryTest {
    private static final Instant HOUR = Instant.parse("2026-11-25T02:00:00Z");

    @Test
    void serializesSnapshotAndHourStartWithTheHeatmapOffset() throws JsonProcessingException {
        final var mapper = Jackson2ObjectMapperBuilder.json().timeZone("UTC").build();
        final var snapshot = new Jt808DashboardHeatmapHistory().snapshot(HOUR.plusMillis(42_123));

        final var json = mapper.readTree(mapper.writeValueAsString(snapshot));

        assertEquals("2026-11-25T10:00:42.123+08:00", json.get("snapshotTime").asText());
        assertEquals("2026-11-25T10:00:00+08:00", json.get("buckets").get(167).get("startTime").asText());
    }

    @Test
    void accumulatesDeltasAndUsesThePeakOfTheSampleTotals() {
        final var history = new Jt808DashboardHeatmapHistory();
        for (int second = 0; second < 3600; second += 5) {
            history.addSample(HOUR.plusSeconds(second), totals(second < 5 ? 1000 : 1180), second == 5 ? 96 : 80);
        }
        history.addSample(HOUR.plusSeconds(3602), totals(1280), 91);
        history.addSample(HOUR.plusSeconds(3607), totals(1295), 70);

        final var buckets = history.snapshot(HOUR.plusSeconds(3607)).buckets();
        assertEquals(168, buckets.size());
        final var completed = buckets.get(166);
        assertEquals("2026-11-25T10:00+08:00", completed.startTime().toString());
        assertEquals(280L, completed.requestCount());
        assertEquals(96L, completed.peakOnlineSessions());
        assertFalse(completed.requestPartial());
        assertFalse(completed.sessionPartial());
        assertEquals(15L, buckets.getLast().requestCount());
        assertEquals(91L, buckets.getLast().peakOnlineSessions());
    }

    @Test
    void omitsStartupBaselineAndDistinguishesZeroFromMissing() {
        final var history = new Jt808DashboardHeatmapHistory();
        final var time = HOUR.plusSeconds(33);
        history.addSample(time, totals(1000), 0);
        final var first = history.snapshot(time).buckets();
        assertNull(first.get(166).peakOnlineSessions());
        assertNull(first.getLast().requestCount());
        assertEquals(0L, first.getLast().peakOnlineSessions());
        assertTrue(first.getLast().requestPartial());
        assertTrue(first.getLast().sessionPartial());

        history.addSample(time.plusSeconds(5), totals(1000), 0);
        assertEquals(0L, history.snapshot(time.plusSeconds(5)).buckets().getLast().requestCount());
        assertNull(first.getLast().requestCount());
        assertNull(new Jt808DashboardHeatmapHistory().snapshot(time).buckets().getLast().requestCount());
    }

    @Test
    void discardsGapsAndDetectsCounterRollbackEvenIfAnotherCounterIncreased() {
        final var history = new Jt808DashboardHeatmapHistory();
        history.addSample(HOUR, totals(10), 1);
        history.addSample(HOUR.plusSeconds(5), totals(15), 3);
        history.addSample(HOUR.plusSeconds(10), new Jt808DashboardHeatmapHistory.RequestTotals(2, 100, 0, 0), 7);
        final var reset = history.snapshot(HOUR.plusSeconds(10)).buckets().getLast();
        assertEquals(5L, reset.requestCount());
        assertEquals(7L, reset.peakOnlineSessions());
        assertTrue(reset.requestPartial());
        assertFalse(reset.sessionPartial());

        final var afterGap = HOUR.plusSeconds(3 * 3600);
        history.addSample(afterGap, totals(900), 4);
        history.addSample(afterGap.plusSeconds(5), totals(904), 5);
        final var buckets = history.snapshot(afterGap.plusSeconds(5)).buckets();
        assertTrue(buckets.get(164).sessionPartial());
        assertNull(buckets.get(165).requestCount());
        assertNull(buckets.get(166).peakOnlineSessions());
        assertEquals(4L, buckets.getLast().requestCount());
        assertEquals(5L, buckets.getLast().peakOnlineSessions());
        assertTrue(buckets.getLast().requestPartial());
        assertTrue(buckets.getLast().sessionPartial());
    }

    @Test
    void ringWrapsAndSnapshotsKeepTheirValuesWhileSamplingContinues() {
        final var history = new Jt808DashboardHeatmapHistory();
        history.addSample(HOUR, totals(0), 111);
        final var before = history.snapshot(HOUR);
        final var wrapped = HOUR.plusSeconds(168 * 3600L);
        final var writer = CompletableFuture.runAsync(() -> {
            for (int index = 0; index < 100; index++) {
                history.addSample(wrapped.plusSeconds(index * 5L), totals(index), index);
            }
        });
        for (int index = 0; index < 100; index++) {
            final var bucket = history.snapshot(wrapped.plusSeconds(500)).buckets().getLast();
            if (bucket.requestCount() != null) {
                assertEquals(bucket.requestCount(), bucket.peakOnlineSessions());
            }
        }
        writer.join();

        final var after = history.snapshot(wrapped.plusSeconds(500)).buckets();
        assertEquals(168, after.size());
        assertEquals(HOUR.plusSeconds(3600), after.getFirst().startTime().toInstant());
        assertEquals(99L, after.getLast().requestCount());
        assertEquals(99L, after.getLast().peakOnlineSessions());
        assertEquals(111L, before.buckets().getLast().peakOnlineSessions());
        assertThrows(UnsupportedOperationException.class, after::removeFirst);
    }

    private static Jt808DashboardHeatmapHistory.RequestTotals totals(long requests) {
        return new Jt808DashboardHeatmapHistory.RequestTotals(requests, 0, 0, 0);
    }
}
