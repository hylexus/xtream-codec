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

package io.github.hylexus.xtream.codec.server.reactive.spec.handler;

import io.github.hylexus.xtream.codec.common.bean.XtreamMethodParameter;
import io.github.hylexus.xtream.codec.core.EntityCodec;
import io.github.hylexus.xtream.codec.core.annotation.XtreamRequestBody;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamExchange;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamRequest;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamResponse;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamSession;
import io.github.hylexus.xtream.codec.server.reactive.spec.exception.RequestHandlerNotFoundException;
import io.github.hylexus.xtream.codec.server.reactive.spec.handler.builtin.DefaultXtreamBlockingHandlerMethodPredicate;
import io.github.hylexus.xtream.codec.server.reactive.spec.handler.builtin.LoggingXtreamRequestExceptionHandler;
import io.github.hylexus.xtream.codec.server.reactive.spec.handler.builtin.XtreamExchangeArgumentResolver;
import io.github.hylexus.xtream.codec.server.reactive.spec.handler.builtin.XtreamRequestArgumentResolver;
import io.github.hylexus.xtream.codec.server.reactive.spec.handler.builtin.XtreamRequestBodyArgumentResolver;
import io.github.hylexus.xtream.codec.server.reactive.spec.handler.builtin.XtreamResponseArgumentResolver;
import io.github.hylexus.xtream.codec.server.reactive.spec.handler.builtin.XtreamSessionArgumentResolver;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Mono;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Codex (AI)
 */
class BuiltinArgumentResolversTest {

    // ---- 辅助方法 ----

    private static XtreamMethodParameter param(int index, Class<?> holder, String methodName, Class<?>... paramTypes) {
        try {
            final Method method = holder.getDeclaredMethod(methodName, paramTypes);
            return new XtreamMethodParameter(index, method);
        } catch (NoSuchMethodException e) {
            throw new RuntimeException(e);
        }
    }

    // 用于提取各种参数类型的方法签名占位类
    @SuppressWarnings("unused")
    static class Handlers {
        void withRequest(XtreamRequest request) {
        }

        void withSession(XtreamSession session) {
        }

        void withExchange(XtreamExchange exchange) {
        }

        void withResponse(XtreamResponse response) {
        }

        void withBody(@XtreamRequestBody ByteBuf body) {
        }

        void withBodyNoSlice(@XtreamRequestBody(bufferAsSlice = false) ByteBuf body) {
        }

        void withNoAnnotation(ByteBuf body) {
        }

        void withString(String s) {
        }

        void withInt(int i) {
        }
    }

    // ---- XtreamRequestArgumentResolver ----

    @Test
    void requestResolverSupportsXtreamRequestAndSubTypes() {
        final var resolver = new XtreamRequestArgumentResolver();
        assertTrue(resolver.supportsParameter(param(0, Handlers.class, "withRequest", XtreamRequest.class)));
        assertFalse(resolver.supportsParameter(param(0, Handlers.class, "withSession", XtreamSession.class)));
        assertFalse(resolver.supportsParameter(param(0, Handlers.class, "withString", String.class)));
    }

    @Test
    void requestResolverReturnsRequestFromExchange() {
        final var resolver = new XtreamRequestArgumentResolver();
        final XtreamExchange exchange = mock(XtreamExchange.class);
        final XtreamRequest request = mock(XtreamRequest.class);
        when(exchange.request()).thenReturn(request);
        final Object result = resolver.resolveArgument(param(0, Handlers.class, "withRequest", XtreamRequest.class), exchange).block();
        assertSame(request, result);
    }

    // ---- XtreamSessionArgumentResolver ----

    @Test
    void sessionResolverSupportsXtreamSessionAndSubTypes() {
        final var resolver = new XtreamSessionArgumentResolver();
        assertTrue(resolver.supportsParameter(param(0, Handlers.class, "withSession", XtreamSession.class)));
        assertFalse(resolver.supportsParameter(param(0, Handlers.class, "withRequest", XtreamRequest.class)));
    }

    @Test
    void sessionResolverReturnsSessionFromExchange() {
        final var resolver = new XtreamSessionArgumentResolver();
        final XtreamExchange exchange = mock(XtreamExchange.class);
        final XtreamSession session = mock(XtreamSession.class);
        when(exchange.session()).thenReturn(Mono.just(session));
        final Object result = resolver.resolveArgument(param(0, Handlers.class, "withSession", XtreamSession.class), exchange).block();
        assertSame(session, result);
    }

    // ---- XtreamExchangeArgumentResolver ----

    @Test
    void exchangeResolverSupportsXtreamExchange() {
        final var resolver = new XtreamExchangeArgumentResolver();
        assertTrue(resolver.supportsParameter(param(0, Handlers.class, "withExchange", XtreamExchange.class)));
        assertFalse(resolver.supportsParameter(param(0, Handlers.class, "withRequest", XtreamRequest.class)));
    }

    @Test
    void exchangeResolverReturnsExchangeItself() {
        final var resolver = new XtreamExchangeArgumentResolver();
        final XtreamExchange exchange = mock(XtreamExchange.class);
        final Object result = resolver.resolveArgument(param(0, Handlers.class, "withExchange", XtreamExchange.class), exchange).block();
        assertSame(exchange, result);
    }

    // ---- XtreamResponseArgumentResolver ----

    @Test
    void responseResolverSupportsXtreamResponse() {
        final var resolver = new XtreamResponseArgumentResolver();
        assertTrue(resolver.supportsParameter(param(0, Handlers.class, "withResponse", XtreamResponse.class)));
        assertFalse(resolver.supportsParameter(param(0, Handlers.class, "withSession", XtreamSession.class)));
    }

    @Test
    void responseResolverReturnsResponseFromExchange() {
        final var resolver = new XtreamResponseArgumentResolver();
        final XtreamExchange exchange = mock(XtreamExchange.class);
        final XtreamResponse response = mock(XtreamResponse.class);
        when(exchange.response()).thenReturn(response);
        final Object result = resolver.resolveArgument(param(0, Handlers.class, "withResponse", XtreamResponse.class), exchange).block();
        assertSame(response, result);
    }

    // ---- XtreamRequestBodyArgumentResolver ----

    @Test
    void bodyResolverRequiresXtreamRequestBodyAnnotation() {
        final var resolver = new XtreamRequestBodyArgumentResolver(mock(EntityCodec.class));
        assertTrue(resolver.supportsParameter(param(0, Handlers.class, "withBody", ByteBuf.class)));
        // 无注解时不支持
        assertFalse(resolver.supportsParameter(param(0, Handlers.class, "withNoAnnotation", ByteBuf.class)));
    }

    @Test
    void bodyResolverWithBufferAsSliceTrueReturnsSlice() {
        final var resolver = new XtreamRequestBodyArgumentResolver(mock(EntityCodec.class));
        final ByteBuf payload = Unpooled.wrappedBuffer(new byte[]{1, 2, 3});
        final XtreamExchange exchange = mock(XtreamExchange.class);
        final XtreamRequest request = mock(XtreamRequest.class);
        when(exchange.request()).thenReturn(request);
        when(request.payload()).thenReturn(payload);
        final Object result = resolver.resolveArgument(param(0, Handlers.class, "withBody", ByteBuf.class), exchange).block();
        // bufferAsSlice=true 时返回 slice，内容相同但是独立的 ByteBuf
        assertInstanceOf(ByteBuf.class, result);
        final ByteBuf resultBuf = (ByteBuf) result;
        assertEquals(payload.readableBytes(), resultBuf.readableBytes());
    }

    @Test
    void bodyResolverWithBufferAsSliceFalseReturnsPayloadDirectly() {
        final var resolver = new XtreamRequestBodyArgumentResolver(mock(EntityCodec.class));
        final ByteBuf payload = Unpooled.wrappedBuffer(new byte[]{1, 2, 3});
        final XtreamExchange exchange = mock(XtreamExchange.class);
        final XtreamRequest request = mock(XtreamRequest.class);
        when(exchange.request()).thenReturn(request);
        when(request.payload()).thenReturn(payload);
        final Object result = resolver.resolveArgument(param(0, Handlers.class, "withBodyNoSlice", ByteBuf.class), exchange).block();
        assertSame(payload, result);
    }

    // ---- LoggingXtreamRequestExceptionHandler ----

    @Test
    void loggingHandlerAbsorbsRequestHandlerNotFoundExceptionAndReturnsEmpty() {
        final var handler = new LoggingXtreamRequestExceptionHandler();
        final XtreamExchange exchange = mock(XtreamExchange.class);
        final var ex = new RequestHandlerNotFoundException(exchange);
        final Mono<Void> result = handler.handleRequestException(exchange, ex);
        // 应返回 empty()，不传播
        assertFalse(result.hasElement().block());
    }

    @Test
    void loggingHandlerRePropagatessOtherExceptions() {
        final var handler = new LoggingXtreamRequestExceptionHandler();
        final XtreamExchange exchange = mock(XtreamExchange.class);
        final RuntimeException ex = new RuntimeException("其他异常");
        final Mono<Void> result = handler.handleRequestException(exchange, ex);
        // 其他异常应重新传播
        Throwable caught = null;
        try {
            result.block();
        } catch (Throwable t) {
            caught = t;
        }
        assertSame(ex, caught);
    }

    // ---- DefaultXtreamBlockingHandlerMethodPredicate ----

    @Test
    void blockingPredicateReturnsTrueForNonPublisherReturnType() throws Exception {
        final var predicate = new DefaultXtreamBlockingHandlerMethodPredicate();
        // void 返回类型不是 Publisher
        final var handlerMethod = mock(io.github.hylexus.xtream.codec.server.reactive.spec.common.XtreamHandlerMethod.class);
        when(handlerMethod.getMethod()).thenReturn(Handlers.class.getDeclaredMethod("withRequest", XtreamRequest.class));
        assertTrue(predicate.isBlockingHandlerMethod(handlerMethod));
    }

    @Test
    void blockingPredicateReturnsFalseForMonoReturnType() throws Exception {
        final var predicate = new DefaultXtreamBlockingHandlerMethodPredicate();
        final var handlerMethod = mock(io.github.hylexus.xtream.codec.server.reactive.spec.common.XtreamHandlerMethod.class);
        when(handlerMethod.getMethod()).thenReturn(ReactiveHandlers.class.getDeclaredMethod("withMono"));
        assertFalse(predicate.isBlockingHandlerMethod(handlerMethod));
    }

    @Test
    void blockingPredicateReturnsFalseForPublisherReturnType() throws Exception {
        final var predicate = new DefaultXtreamBlockingHandlerMethodPredicate();
        final var handlerMethod = mock(io.github.hylexus.xtream.codec.server.reactive.spec.common.XtreamHandlerMethod.class);
        when(handlerMethod.getMethod()).thenReturn(ReactiveHandlers.class.getDeclaredMethod("withPublisher"));
        assertFalse(predicate.isBlockingHandlerMethod(handlerMethod));
    }

    @SuppressWarnings("unused")
    static class ReactiveHandlers {
        public Mono<Void> withMono() {
            return Mono.empty();
        }

        public Publisher<Void> withPublisher() {
            return Mono.empty();
        }
    }
}
