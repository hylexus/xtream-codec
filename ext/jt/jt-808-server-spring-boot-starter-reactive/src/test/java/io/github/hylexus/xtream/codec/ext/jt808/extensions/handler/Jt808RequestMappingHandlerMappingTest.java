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

package io.github.hylexus.xtream.codec.ext.jt808.extensions.handler;

import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ProtocolVersion;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestHeader;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamExchange;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamSchedulerRegistry;
import io.github.hylexus.xtream.codec.server.reactive.spec.common.XtreamHandlerMethod;
import io.github.hylexus.xtream.codec.server.reactive.spec.handler.builtin.DefaultXtreamBlockingHandlerMethodPredicate;
import io.github.hylexus.xtream.codec.server.reactive.spec.resources.DefaultXtreamSchedulerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import reactor.core.scheduler.Schedulers;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Codex (AI)
 */
class Jt808RequestMappingHandlerMappingTest {

    private Jt808RequestMappingHandlerMapping mapping;

    @Jt808RequestHandler
    static class SampleHandler {
        @Jt808RequestHandlerMapping(messageIds = {0x0100}, versions = {Jt808ProtocolVersion.AUTO_DETECTION})
        public void register() {
        }

        @Jt808RequestHandlerMapping(messageIds = {0x0200}, versions = {Jt808ProtocolVersion.VERSION_2013, Jt808ProtocolVersion.VERSION_2019})
        public void location() {
        }
    }

    @BeforeEach
    void setUp() {
        final var immediate = Schedulers.immediate();
        final var registry = new DefaultXtreamSchedulerRegistry(immediate, immediate, immediate);
        final var predicate = new DefaultXtreamBlockingHandlerMethodPredicate();
        this.mapping = new Jt808RequestMappingHandlerMapping(registry, predicate);

        // 用 ApplicationContext mock 提供 handler bean
        final var ctx = mock(ApplicationContext.class);
        final var handler = new SampleHandler();
        when(ctx.getBeansWithAnnotation(Jt808RequestHandler.class))
                .thenReturn(Map.of("sampleHandler", handler));
        this.mapping.setApplicationContext(ctx);
        try {
            this.mapping.afterPropertiesSet();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static XtreamExchange exchange(int messageId, Jt808ProtocolVersion version) {
        final Jt808RequestHeader header = mock(Jt808RequestHeader.class);
        lenient().when(header.messageId()).thenReturn(messageId);
        lenient().when(header.version()).thenReturn(version);
        final Jt808Request request = mock(Jt808Request.class);
        lenient().when(request.header()).thenReturn(header);
        final XtreamExchange exchange = mock(XtreamExchange.class);
        lenient().when(exchange.request()).thenReturn(request);
        return exchange;
    }

    @Test
    void registrationMessageIsRoutedToRegisterHandler() {
        final Object handler = this.mapping.getHandler(exchange(0x0100, Jt808ProtocolVersion.AUTO_DETECTION)).block();
        assertNotNull(handler);
        assertInstanceOfXtreamHandlerMethod(handler);
    }

    @Test
    void locationMessageIsRoutedFor2013Version() {
        final Object handler = this.mapping.getHandler(exchange(0x0200, Jt808ProtocolVersion.VERSION_2013)).block();
        assertNotNull(handler);
    }

    @Test
    void locationMessageIsRoutedFor2019Version() {
        final Object handler = this.mapping.getHandler(exchange(0x0200, Jt808ProtocolVersion.VERSION_2019)).block();
        assertNotNull(handler);
    }

    @Test
    void unknownMessageIdReturnsEmpty() {
        final Object handler = this.mapping.getHandler(exchange(0x9999, Jt808ProtocolVersion.AUTO_DETECTION)).block();
        assertNull(handler);
    }

    @Test
    void autoDetectionVersionFallsBackWhenExactVersionMissing() {
        // 0x0100 注册了 AUTO_DETECTION，查询 VERSION_2011 应回落到 AUTO_DETECTION
        final Object handler = this.mapping.getHandler(exchange(0x0100, Jt808ProtocolVersion.VERSION_2011)).block();
        assertNotNull(handler);
    }

    @Test
    void version2011NotRegisteredForLocationReturnsNull() {
        // 0x0200 只注册了 2013/2019，没有 AUTO_DETECTION，查 2011 应返回 null
        final Object handler = this.mapping.getHandler(exchange(0x0200, Jt808ProtocolVersion.VERSION_2011)).block();
        assertNull(handler);
    }

    @Test
    void mappingsContainAllRegisteredMessageIds() {
        final var mappings = this.mapping.getMappings();
        assertTrue(mappings.containsKey(0x0100));
        assertTrue(mappings.containsKey(0x0200));
    }

    @Test
    void nonJt808RequestReturnsEmpty() {
        // 非 Jt808Request 的 exchange 应返回 Mono.empty()
        final XtreamExchange exchange = mock(XtreamExchange.class);
        final var request = mock(io.github.hylexus.xtream.codec.server.reactive.spec.XtreamRequest.class);
        when(exchange.request()).thenReturn(request);
        final Object handler = this.mapping.getHandler(exchange).block();
        assertNull(handler);
    }

    @Test
    void mappingOrderIsZero() {
        assertEquals(0, this.mapping.order());
    }

    @Test
    void twoVersionsMappedToSameMessageIdAreStoredSeparately() {
        final var versions = this.mapping.getMappings().get(0x0200);
        assertNotNull(versions);
        assertEquals(2, versions.size());
        assertTrue(versions.containsKey(Jt808ProtocolVersion.VERSION_2013));
        assertTrue(versions.containsKey(Jt808ProtocolVersion.VERSION_2019));
    }

    private static void assertInstanceOfXtreamHandlerMethod(Object obj) {
        assertTrue(obj instanceof XtreamHandlerMethod, "期望 XtreamHandlerMethod，实际是 " + obj.getClass());
    }
}
