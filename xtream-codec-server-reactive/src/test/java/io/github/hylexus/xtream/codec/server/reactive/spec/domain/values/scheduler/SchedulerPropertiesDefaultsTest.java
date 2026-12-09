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

package io.github.hylexus.xtream.codec.server.reactive.spec.domain.values.scheduler;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Codex (AI)
 */
class SchedulerPropertiesDefaultsTest {

    @Test
    void parallelPropertiesHaveExpectedDefaults() {
        final var props = new ParallelProperties();
        assertEquals("x-parallel", props.getThreadNamePrefix());
        assertTrue(props.isDaemon());
        assertTrue(props.isRejectBlockingTask());
        assertTrue(props.getParallelism() > 0);
    }

    @Test
    void parallelPropertiesFluentSettersRoundTrip() {
        final var props = new ParallelProperties()
                .setThreadNamePrefix("my-parallel")
                .setDaemon(false)
                .setRejectBlockingTask(false)
                .setParallelism(4);
        assertEquals("my-parallel", props.getThreadNamePrefix());
        assertEquals(false, props.isDaemon());
        assertEquals(false, props.isRejectBlockingTask());
        assertEquals(4, props.getParallelism());
    }

    @Test
    void boundedElasticPropertiesHaveExpectedDefaults() {
        final var props = new BoundedElasticProperties();
        assertEquals("x-bounded-elastic", props.getThreadNamePrefix());
        assertTrue(props.isDaemon());
        assertTrue(props.isRejectBlockingTask());
        assertTrue(props.getThreadCapacity() >= 16);
        assertTrue(props.getQueuedTaskCapacity() > 0);
        assertEquals(Duration.ofMinutes(1), props.getTtl());
    }

    @Test
    void boundedElasticPropertiesFluentSettersRoundTrip() {
        final var ttl = Duration.ofSeconds(30);
        final var props = new BoundedElasticProperties()
                .setThreadNamePrefix("be")
                .setDaemon(false)
                .setRejectBlockingTask(false)
                .setThreadCapacity(8)
                .setQueuedTaskCapacity(100)
                .setTtl(ttl);
        assertEquals("be", props.getThreadNamePrefix());
        assertEquals(false, props.isDaemon());
        assertEquals(false, props.isRejectBlockingTask());
        assertEquals(8, props.getThreadCapacity());
        assertEquals(100, props.getQueuedTaskCapacity());
        assertEquals(ttl, props.getTtl());
    }

    @Test
    void virtualThreadPropertiesHaveExpectedDefaults() {
        final var props = new VirtualThreadProperties();
        assertEquals("x-vt", props.getPrefix());
        assertEquals(0L, props.getStart());
        assertTrue(props.isInheritInheritableThreadLocals());
    }

    @Test
    void virtualThreadPropertiesFluentSettersRoundTrip() {
        final var props = new VirtualThreadProperties()
                .setPrefix("vt")
                .setStart(10L)
                .setInheritInheritableThreadLocals(false);
        assertEquals("vt", props.getPrefix());
        assertEquals(10L, props.getStart());
        assertEquals(false, props.isInheritInheritableThreadLocals());
    }

    @Test
    void singlePropertiesHaveExpectedDefaults() {
        final var props = new SingleProperties();
        assertEquals("x-single", props.getThreadNamePrefix());
        assertTrue(props.isDaemon());
        assertTrue(props.isRejectBlockingTask());
    }

    @Test
    void singlePropertiesFluentSettersRoundTrip() {
        final var props = new SingleProperties()
                .setThreadNamePrefix("single")
                .setDaemon(false)
                .setRejectBlockingTask(false);
        assertEquals("single", props.getThreadNamePrefix());
        assertEquals(false, props.isDaemon());
        assertEquals(false, props.isRejectBlockingTask());
    }

    @Test
    void toStringContainsKeyFields() {
        assertTrue(new ParallelProperties().toString().contains("x-parallel"));
        assertTrue(new BoundedElasticProperties().toString().contains("x-bounded-elastic"));
        assertTrue(new VirtualThreadProperties().toString().contains("x-vt"));
        assertTrue(new SingleProperties().toString().contains("x-single"));
    }
}
