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

package io.github.hylexus.xtream.codec.ext.jt808.dashboard.controller;

import io.github.hylexus.xtream.codec.base.web.domain.dto.PageableDto;
import io.github.hylexus.xtream.codec.common.bean.BeanDescriptor;
import io.github.hylexus.xtream.codec.core.BeanMetadataRegistry;
import io.github.hylexus.xtream.codec.core.FieldCodecRegistry;
import io.github.hylexus.xtream.codec.core.FieldCodecRegistry.CodecDescriptor;
import io.github.hylexus.xtream.codec.core.annotation.NumberEndian;
import io.github.hylexus.xtream.codec.core.annotation.NumberSignedness;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.controller.BuiltinJt808DashboardPublisherController.EventPublisherInfo;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.dto.BeanMetadataDto;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.dto.CodecMetadataDto;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.Jt808DashboardCodecService;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEventPublisher;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEventSubscriberInfo.DefaultXtreamEventSubscriberInfo;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardListSortingTest {
    @Test
    void subscribersAreSortedBeforePagingAndUseIdToBreakTies() {
        final var publisher = mock(XtreamEventPublisher.class);
        final var controller = new BuiltinJt808DashboardPublisherController(publisher);
        final var started = Instant.parse("2026-01-01T00:00:00Z");
        final var older = new DefaultXtreamEventSubscriberInfo("old", Set.of(), Set.of(), started, Map.of());
        final var newerA = new DefaultXtreamEventSubscriberInfo("new-a", Set.of(), Set.of(), started.plusSeconds(1), Map.of());
        final var newerB = new DefaultXtreamEventSubscriberInfo("new-b", Set.of(), Set.of(), started.plusSeconds(1), Map.of());
        when(publisher.subscriberCount()).thenReturn(3);
        when(publisher.subscriberView()).thenAnswer(ignored -> Stream.of(newerB, older, newerA));

        WebTestClient.bindToController(controller).build()
                .get().uri("/dashboard-api/jt808/v1/event-publisher/subscribers?pageSize=2")
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.total").isEqualTo(3)
                .jsonPath("$.data[0].id").isEqualTo("new-a")
                .jsonPath("$.data[1].id").isEqualTo("new-b");
        final var query = new PageableDto().setPageSize(2);
        assertEquals(List.of("old", "new-a"),
                controller.list(query, "asc").getData().stream().map(EventPublisherInfo::id).toList());

        query.setPageNumber(2);
        final var second = controller.list(query, "asc");
        assertEquals(3, second.getTotal());
        assertEquals(List.of("new-b"), second.getData().stream().map(EventPublisherInfo::id).toList());
    }

    @Test
    void codecsSortFilteredResultsByDisplayedClassNameOrKeyBeforePaging() {
        final var metadata = mock(BeanMetadataRegistry.class);
        final var codecs = mock(FieldCodecRegistry.class);
        final var controller = new BuiltinJt808DashboardCodecController(mock(Jt808DashboardCodecService.class), metadata);
        when(metadata.getFieldCodecRegistry()).thenReturn(codecs);
        when(codecs.descriptors()).thenAnswer(ignored -> Stream.of(
                codec("z", "aaa.ZuluCodec", true),
                codec("c", "bbb.AlphaCodec", true),
                codec("a", "ccc.BetaCodec", true),
                codec("b", "zzz.AlphaCodec", true),
                codec("custom", "aaa.CUSTOM", false)));

        final var query = new CodecMetadataDto().setBuiltin(true);
        assertEquals(List.of("z", "c", "a", "b"),
                controller.codecDescriptors(query, null, "asc").getData().stream().map(CodecDescriptor::key).toList());
        assertEquals(List.of("a", "b", "c", "z"),
                controller.codecDescriptors(query, "key", "asc").getData().stream().map(CodecDescriptor::key).toList());
        assertEquals(List.of("b", "c", "a", "z"),
                controller.codecDescriptors(query, "rawClassName", "asc").getData().stream().map(CodecDescriptor::key).toList());

        WebTestClient.bindToController(controller).build()
                .get().uri("/dashboard-api/jt808/v1/codec/codec-metadata?builtin=true&sortBy=rawClassName&sortDirection=desc&pageSize=2&pageNumber=2")
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.total").isEqualTo(4)
                .jsonPath("$.data[0].key").isEqualTo("b")
                .jsonPath("$.data[1].key").isEqualTo("c");
    }

    @Test
    void beansSortFilteredResultsByDisplayedClassNameBeforePaging() {
        final var metadata = mock(BeanMetadataRegistry.class);
        final var controller = new BuiltinJt808DashboardCodecController(mock(Jt808DashboardCodecService.class), metadata);
        when(metadata.beanDescriptors()).thenAnswer(ignored -> Stream.of(
                bean("aaa.match.Zulu"),
                bean("zzz.match.Alpha"),
                bean("aaa.match.Beta"),
                bean("bbb.match.Alpha"),
                bean("ccc.other.Gamma")));

        final var query = new BeanMetadataDto().setClassName("match");
        assertEquals(List.of("aaa.match.Zulu", "zzz.match.Alpha", "aaa.match.Beta", "bbb.match.Alpha"),
                controller.beanMetadata(query).getData().stream().map(BeanDescriptor::rawClass).toList());
        query.setSortDirection("asc");
        assertEquals(List.of("bbb.match.Alpha", "zzz.match.Alpha", "aaa.match.Beta", "aaa.match.Zulu"),
                controller.beanMetadata(query).getData().stream().map(BeanDescriptor::rawClass).toList());

        WebTestClient.bindToController(controller).build()
                .get().uri("/dashboard-api/jt808/v1/codec/bean-metadata?className=match&sortDirection=desc&pageSize=2&pageNumber=2")
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.total").isEqualTo(4)
                .jsonPath("$.data[0].rawClass").isEqualTo("bbb.match.Alpha")
                .jsonPath("$.data[1].rawClass").isEqualTo("zzz.match.Alpha");
    }

    private static BeanDescriptor bean(String rawClass) {
        return new BeanDescriptor(rawClass, BeanDescriptor.BeanType.CLASS, "", List.of());
    }

    private static CodecDescriptor codec(String key, String implementation, boolean builtin) {
        return new CodecDescriptor(key, implementation, NumberSignedness.NONE, "NONE", builtin, NumberEndian.NONE);
    }
}
