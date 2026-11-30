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

import com.fasterxml.jackson.databind.JsonNode;
import io.github.hylexus.xtream.codec.ext.jt808.boot.properties.XtreamJt808ServerProperties;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.boot.properties.XtreamJt808ServerDashboardProperties;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl.DefaultJt808DashboardMappingService;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl.Jt808DashboardHeatmapSampler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class Jt808DashboardNoticeConfigurationTest {
    private static final String PREFIX = "jt808-server.features.dashboard";
    private static final String NOTICE_PREFIX = PREFIX + ".notice.";

    @Test
    void exposesConfiguredTitleContentAndStatusInServerInfo() {
        final var content = "开发调试环境。\n请勿用于生产环境。";
        for (final var status : List.of("default", "accent", "success", "warning", "danger")) {
            final var features = serverInfo(Map.of(
                    NOTICE_PREFIX + "status", " " + status + " ",
                    NOTICE_PREFIX + "title", " 开发演示环境 ",
                    NOTICE_PREFIX + "content", "  " + content + "\n"))
                    .path("dashboardFeatures");

            final var notice = features.path("notice");
            assertThat(notice.path("title").asText()).isEqualTo("开发演示环境");
            assertThat(notice.path("content").asText()).isEqualTo(content);
            assertThat(notice.path("status").asText()).isEqualTo(status);
            assertThat(features.path("metricsHeatmapEnabled").isBoolean()).isTrue();
        }
    }

    @Test
    void exposesTitleWithoutContent() {
        final var notice = serverInfo(Map.of(NOTICE_PREFIX + "title", "开发演示环境"))
                .path("dashboardFeatures").path("notice");
        assertThat(notice.path("title").asText()).isEqualTo("开发演示环境");
        assertThat(notice.has("content")).isFalse();
        assertThat(notice.path("status").asText()).isEqualTo("accent");
    }

    @Test
    void usesAccentForContentWithBlankOrUnknownStatus() {
        for (final var status : List.of(" ", "info")) {
            final var notice = serverInfo(Map.of(
                    NOTICE_PREFIX + "status", status,
                    NOTICE_PREFIX + "content", "开发调试环境。"))
                    .path("dashboardFeatures").path("notice");
            assertThat(notice.path("content").asText()).isEqualTo("开发调试环境。");
            assertThat(notice.has("title")).isFalse();
            assertThat(notice.path("status").asText()).isEqualTo("accent");
        }
    }

    @Test
    void omitsUnconfiguredAndBlankNotices() {
        for (final var properties : List.of(
                Map.<String, String>of(),
                Map.of(NOTICE_PREFIX + "status", "warning", NOTICE_PREFIX + "title", " ", NOTICE_PREFIX + "content", " \t\n"))) {
            final var features = serverInfo(properties).path("dashboardFeatures");
            assertThat(features.has("notice")).isFalse();
        }
    }

    private JsonNode serverInfo(Map<String, String> properties) {
        final var dashboardProperties = new Binder(new MapConfigurationPropertySource(properties))
                .bindOrCreate(PREFIX, XtreamJt808ServerDashboardProperties.class);
        final var controller = new BuiltinJt808DashboardConfiguration().builtinJt808DashboardCommonController(
                new XtreamJt808ServerProperties(), dashboardProperties,
                new DefaultJt808DashboardMappingService(List.of()),
                new StaticListableBeanFactory().getBeanProvider(Jt808DashboardHeatmapSampler.class));
        return Jackson2ObjectMapperBuilder.json().build().valueToTree(controller.serverInfo());
    }
}
