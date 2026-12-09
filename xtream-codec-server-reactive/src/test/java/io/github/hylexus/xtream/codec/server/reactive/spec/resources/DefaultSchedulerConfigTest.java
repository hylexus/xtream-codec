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

package io.github.hylexus.xtream.codec.server.reactive.spec.resources;

import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamSchedulerRegistry;
import org.junit.jupiter.api.Test;

import java.io.Serializable;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Codex (AI)
 */
class DefaultSchedulerConfigTest {

    private static XtreamSchedulerRegistry.SchedulerConfigBuilder builder(String name) {
        return new DefaultSchedulerConfig.DefaultSchedulerConfigBuilder().name(name);
    }

    @Test
    void builderCreatesConfigWithAllFields() {
        final var config = (DefaultSchedulerConfig) builder("test-scheduler")
                .virtualThread(true)
                .rejectBlocking(false)
                .metricsEnabled(true)
                .metricsPrefix("xtream.test")
                .remark("测试调度器")
                .metadata(Map.of("key", "value"))
                .build();

        assertEquals("test-scheduler", config.name());
        assertTrue(config.virtualThread());
        assertFalse(config.rejectBlocking());
        assertTrue(config.metricsEnabled());
        assertEquals("xtream.test", config.metricsPrefix());
        assertEquals("测试调度器", config.remark());
        assertEquals("value", config.metadata().get("key"));
    }

    @Test
    void metricsEnabledWithoutPrefixThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                builder("bad-scheduler")
                        .metricsEnabled(true)
                        .build()
        );
    }

    @Test
    void metricsEnabledWithEmptyPrefixThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                builder("bad-scheduler")
                        .metricsEnabled(true)
                        .metricsPrefix("")
                        .build()
        );
    }

    @Test
    void metricsDisabledWithoutPrefixIsAllowed() {
        final var config = builder("no-metrics")
                .metricsEnabled(false)
                .build();
        assertNotNull(config);
        assertFalse(config.metricsEnabled());
    }

    @Test
    void metadataDefaultsToEmptyMap() {
        final var config = builder("default-meta").build();
        assertNotNull(config.metadata());
        assertTrue(config.metadata().isEmpty());
    }

    @Test
    void metricsPrefixDefaultsToEmptyStringWhenDisabled() {
        final var config = (DefaultSchedulerConfig) builder("no-metrics").metricsEnabled(false).build();
        assertEquals("", config.metricsPrefix());
    }

    @Test
    void remarkIsNullByDefault() {
        final var config = (DefaultSchedulerConfig) builder("no-remark").build();
        assertEquals(null, config.remark());
    }

    @Test
    void toStringContainsNameAndMetrics() {
        final var config = builder("scheduler-x")
                .metricsEnabled(true)
                .metricsPrefix("x.prefix")
                .build();
        final String s = config.toString();
        assertTrue(s.contains("scheduler-x"));
        assertTrue(s.contains("x.prefix"));
    }

    @Test
    void metadataRoundTrip() {
        final Map<String, Serializable> meta = Map.of("region", "cn-east", "tier", 1);
        final var config = builder("with-meta")
                .metadata(meta)
                .build();
        assertEquals("cn-east", config.metadata().get("region"));
        assertEquals(1, config.metadata().get("tier"));
    }
}
