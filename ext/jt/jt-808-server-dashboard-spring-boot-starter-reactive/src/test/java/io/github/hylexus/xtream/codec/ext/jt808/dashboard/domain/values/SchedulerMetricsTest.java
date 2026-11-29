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

package io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values;

import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamSchedulerRegistry;
import io.micrometer.core.instrument.LongTaskTimer;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SchedulerMetricsTest {

    @Test
    void preservesSubsecondMaximumInSeconds() {
        final var registry = new SimpleMeterRegistry();
        try {
            final var completed = Timer.builder("completed").register(registry);
            completed.record(Duration.ofNanos(380_000));
            completed.record(Duration.ofNanos(150_000));
            final var metrics = new SchedulerMetrics(
                    XtreamSchedulerRegistry.SchedulerConfig.ofDefault("scheduler"),
                    LongTaskTimer.builder("active").register(registry),
                    completed,
                    LongTaskTimer.builder("pending").register(registry),
                    new SchedulerMetrics.Submitted(2, 0, 0, 0)
            );

            assertEquals(2, metrics.value().completed().count());
            assertEquals(0.00053, metrics.value().completed().total(), 1e-12);
            assertEquals(0.00038, metrics.value().completed().max(), 1e-12);
        } finally {
            registry.close();
        }
    }
}
