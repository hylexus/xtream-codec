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

package io.github.hylexus.xtream.codec.ext.jt808.dashboard.boot.configuration;

import io.github.hylexus.xtream.codec.ext.jt808.dashboard.controller.BuiltinJt808DashboardHeatmapController;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.Jt808ServerSimpleMetricsHolder;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl.Jt808DashboardHeatmapSampler;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class Jt808DashboardHeatmapConfigurationTest {
    private static final String SWITCH = "jt808-server.features.dashboard.metrics-heatmap.enabled=";
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(BuiltinJt808DashboardConfiguration.HeatmapConfiguration.class)
            .withBean(Jt808ServerSimpleMetricsHolder.class, () -> new BuiltinJt808DashboardConfiguration().metricsHolder());

    @Test
    void excludesTheSamplerAndControllerWhenDisabled() {
        this.runner.run(context -> {
            assertThat(context).doesNotHaveBean(Jt808DashboardHeatmapSampler.class);
            assertThat(context).doesNotHaveBean(BuiltinJt808DashboardHeatmapController.class);
        });
        this.runner.withPropertyValues(SWITCH + "false").run(context -> {
            assertThat(context).doesNotHaveBean(Jt808DashboardHeatmapSampler.class);
            assertThat(context).doesNotHaveBean(BuiltinJt808DashboardHeatmapController.class);
        });
    }

    @Test
    void excludesTheSamplerAndControllerWhenDashboardAutoConfigurationIsDisabled() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(XtreamExtJt808ServerAutoConfiguration.class))
                .withPropertyValues(SWITCH + "true", "jt808-server.dashboard.enabled=false")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(Jt808DashboardHeatmapSampler.class);
                    assertThat(context).doesNotHaveBean(BuiltinJt808DashboardHeatmapController.class);
                });
    }

    @Test
    void registersOneSamplerAndOneControllerWithTheDebugAppDashboardProperties() {
        this.runner.withPropertyValues(SWITCH + "true", "jt808-server.features.dashboard.enabled=false").run(context -> {
            assertThat(context).hasSingleBean(Jt808DashboardHeatmapSampler.class);
            assertThat(context).hasSingleBean(BuiltinJt808DashboardHeatmapController.class);
            final var controller = context.getBean(BuiltinJt808DashboardHeatmapController.class);
            assertThat(controller.heatmap().buckets()).hasSize(168);
        });
    }
}
