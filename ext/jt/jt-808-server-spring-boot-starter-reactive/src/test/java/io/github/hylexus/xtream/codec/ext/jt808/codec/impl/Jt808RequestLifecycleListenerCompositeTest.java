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

package io.github.hylexus.xtream.codec.ext.jt808.codec.impl;

import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808RequestLifecycleListener;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Session;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamExchange;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import reactor.netty.NettyInbound;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * @author Codex (AI)
 */
@NullMarked
class Jt808RequestLifecycleListenerCompositeTest {

    // ---- 辅助夹具 ----

    /**
     * 记录每次回调的监听器。
     */
    private static final class RecordingListener implements Jt808RequestLifecycleListener {
        final List<String> calls = new ArrayList<>();

        @Override
        public void afterRequestDecoded(NettyInbound nettyInbound, ByteBuf rawPayload, Jt808Request request) {
            this.calls.add("afterRequestDecoded");
        }

        @Override
        public void afterSubPackageMerged(XtreamExchange exchange, Jt808Request mergedRequest) {
            this.calls.add("afterSubPackageMerged");
        }

        @Override
        public void beforeResponseSend(Jt808Request request, ByteBuf response) {
            this.calls.add("beforeResponseSend");
        }

        @Override
        public void beforeCommandSend(Jt808Session session, ByteBuf command) {
            this.calls.add("beforeCommandSend");
        }
    }

    // ---- 测试 ----

    @Test
    void emptyCompositeInvokesNoListeners() {
        final var composite = new Jt808RequestLifecycleListenerComposite(List.of());
        // 对空列表的调用不应抛出异常
        composite.afterRequestDecoded(mock(NettyInbound.class), Unpooled.EMPTY_BUFFER, mock(Jt808Request.class));
        composite.afterSubPackageMerged(mock(XtreamExchange.class), mock(Jt808Request.class));
        composite.beforeResponseSend(mock(Jt808Request.class), Unpooled.EMPTY_BUFFER);
        composite.beforeCommandSend(mock(Jt808Session.class), Unpooled.EMPTY_BUFFER);
    }

    @Test
    void allFourCallbacksAreForwardedToEachListener() {
        final var first = new RecordingListener();
        final var second = new RecordingListener();
        final var composite = new Jt808RequestLifecycleListenerComposite(List.of(first, second));

        composite.afterRequestDecoded(mock(NettyInbound.class), Unpooled.EMPTY_BUFFER, mock(Jt808Request.class));
        composite.afterSubPackageMerged(mock(XtreamExchange.class), mock(Jt808Request.class));
        composite.beforeResponseSend(mock(Jt808Request.class), Unpooled.EMPTY_BUFFER);
        composite.beforeCommandSend(mock(Jt808Session.class), Unpooled.EMPTY_BUFFER);

        final List<String> expected = List.of(
                "afterRequestDecoded", "afterSubPackageMerged", "beforeResponseSend", "beforeCommandSend"
        );
        assertEquals(expected, first.calls);
        assertEquals(expected, second.calls);
    }

    @Test
    void listenersAreInvokedInRegistrationOrder() {
        final List<String> order = new ArrayList<>();
        final Jt808RequestLifecycleListener listenerA = new Jt808RequestLifecycleListener() {
            @Override
            public void beforeResponseSend(Jt808Request request, ByteBuf response) {
                order.add("A");
            }
        };
        final Jt808RequestLifecycleListener listenerB = new Jt808RequestLifecycleListener() {
            @Override
            public void beforeResponseSend(Jt808Request request, ByteBuf response) {
                order.add("B");
            }
        };
        final Jt808RequestLifecycleListener listenerC = new Jt808RequestLifecycleListener() {
            @Override
            public void beforeResponseSend(Jt808Request request, ByteBuf response) {
                order.add("C");
            }
        };
        final var composite = new Jt808RequestLifecycleListenerComposite(List.of(listenerA, listenerB, listenerC));
        composite.beforeResponseSend(mock(Jt808Request.class), Unpooled.EMPTY_BUFFER);
        assertEquals(List.of("A", "B", "C"), order);
    }

    @Test
    void exceptionInOneListenerPropagatesAndSkipsRemaining() {
        // composite 本身不吞异常，抛出即中止
        final var recording = new RecordingListener();
        final Jt808RequestLifecycleListener throwing = new Jt808RequestLifecycleListener() {
            @Override
            public void beforeCommandSend(Jt808Session session, ByteBuf command) {
                throw new RuntimeException("测试异常");
            }
        };
        final var composite = new Jt808RequestLifecycleListenerComposite(List.of(throwing, recording));
        assertThrows(RuntimeException.class,
                () -> composite.beforeCommandSend(mock(Jt808Session.class), Unpooled.EMPTY_BUFFER));
        // throwing 抛出后，recording 不应被调用
        assertEquals(List.of(), recording.calls);
    }
}
