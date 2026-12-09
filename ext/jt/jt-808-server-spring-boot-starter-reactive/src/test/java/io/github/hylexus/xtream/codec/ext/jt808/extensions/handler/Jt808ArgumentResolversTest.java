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

import io.github.hylexus.xtream.codec.common.bean.XtreamMethodParameter;
import io.github.hylexus.xtream.codec.core.EntityCodec;
import io.github.hylexus.xtream.codec.ext.jt808.spec.AbstractJt808Message;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestEntity;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestHeader;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ServerType;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamExchange;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Codex (AI)
 */
class Jt808ArgumentResolversTest {

    // ---- 夹具 ----

    /** 带 Jt808Request 构造器的测试消息。 */
    public static class SampleMessage extends AbstractJt808Message {
        public SampleMessage(Jt808Request request) {
            super(request);
        }
    }

    @SuppressWarnings("unused")
    static class Handlers {
        void withMessage(SampleMessage message) {
        }

        void withEntity(Jt808RequestEntity<SampleBody> entity) {
        }

        void withByteBufEntity(Jt808RequestEntity<ByteBuf> entity) {
        }

        void withPlain(String s) {
        }
    }

    public static class SampleBody {
        private final String value;

        public SampleBody(String value) {
            this.value = value;
        }

        public String getValue() {
            return this.value;
        }
    }

    private static XtreamMethodParameter param(int index, String methodName, Class<?>... paramTypes) {
        try {
            final Method method = Handlers.class.getDeclaredMethod(methodName, paramTypes);
            return new XtreamMethodParameter(index, method);
        } catch (NoSuchMethodException e) {
            throw new RuntimeException(e);
        }
    }

    private static Jt808Request jt808Request(Jt808RequestHeader header, ByteBuf payload) {
        final Jt808Request request = mock(Jt808Request.class);
        lenient().when(request.requestId()).thenReturn("req-1");
        lenient().when(request.traceId()).thenReturn("trace-1");
        lenient().when(request.serverType()).thenReturn(Jt808ServerType.INSTRUCTION_SERVER);
        lenient().when(request.type()).thenReturn(io.github.hylexus.xtream.codec.server.reactive.spec.XtreamInbound.Type.TCP);
        lenient().when(request.calculatedCheckSum()).thenReturn(0x11);
        lenient().when(request.originalCheckSum()).thenReturn(0x22);
        lenient().when(request.header()).thenReturn(header);
        lenient().when(request.payload()).thenReturn(payload);
        lenient().when(request.version()).thenReturn(2013);
        lenient().when(request.castAs(Jt808Request.class)).thenReturn(request);
        return request;
    }

    private static Jt808RequestHeader header(int messageId) {
        final Jt808RequestHeader header = mock(Jt808RequestHeader.class);
        lenient().when(header.messageId()).thenReturn(messageId);
        return header;
    }

    private static XtreamExchange exchange(Jt808Request request) {
        final XtreamExchange exchange = mock(XtreamExchange.class);
        lenient().when(exchange.request()).thenReturn(request);
        return exchange;
    }

    // ---- Jt808MessageArgumentResolver ----

    @Test
    void messageResolverSupportsAbstractJt808MessageSubtypes() {
        final var resolver = new Jt808MessageArgumentResolver(mock(EntityCodec.class));
        assertTrue(resolver.supportsParameter(param(0, "withMessage", SampleMessage.class)));
        // 非 AbstractJt808Message 子类不支持
        assertFalse(resolver.supportsParameter(param(0, "withPlain", String.class)));
    }

    @Test
    void messageResolverDecodesIntoNewlyCreatedInstance() {
        final ByteBuf payload = Unpooled.wrappedBuffer(new byte[]{1, 2, 3});
        final Jt808Request request = jt808Request(header(0x0100), payload);
        final XtreamExchange exchange = exchange(request);

        final EntityCodec codec = mock(EntityCodec.class);
        final SampleMessage decoded = new SampleMessage(request);
        when(codec.decode(org.mockito.ArgumentMatchers.eq(2013), org.mockito.ArgumentMatchers.any(SampleMessage.class), org.mockito.ArgumentMatchers.any(ByteBuf.class)))
                .thenReturn(decoded);

        final var resolver = new Jt808MessageArgumentResolver(codec);
        final Object result = resolver.resolveArgument(param(0, "withMessage", SampleMessage.class), exchange).block();

        // decode(int, T, ByteBuf) 以实例形式调用，返回值即解析结果
        assertSame(decoded, result);
    }

    @Test
    void messageResolverDecodesWithRequestVersion() {
        final ByteBuf payload = Unpooled.wrappedBuffer(new byte[]{1});
        final Jt808Request request = jt808Request(header(0x0100), payload);
        lenient().when(request.version()).thenReturn(2019);
        final XtreamExchange exchange = exchange(request);

        final EntityCodec codec = mock(EntityCodec.class);
        when(codec.decode(org.mockito.ArgumentMatchers.eq(2019), org.mockito.ArgumentMatchers.any(SampleMessage.class), org.mockito.ArgumentMatchers.any(ByteBuf.class)))
                .thenAnswer(invocation -> invocation.getArgument(1));

        final var resolver = new Jt808MessageArgumentResolver(codec);
        final Object result = resolver.resolveArgument(param(0, "withMessage", SampleMessage.class), exchange).block();
        assertInstanceOf(SampleMessage.class, result);
    }

    // ---- Jt808RequestEntityArgumentResolver ----

    @Test
    void entityResolverSupportsExactlyJt808RequestEntity() {
        final var resolver = new Jt808RequestEntityArgumentResolver(mock(EntityCodec.class));
        assertTrue(resolver.supportsParameter(param(0, "withEntity", Jt808RequestEntity.class)));
        // 参数类型精确匹配 Jt808RequestEntity 才支持
        assertFalse(resolver.supportsParameter(param(0, "withMessage", SampleMessage.class)));
    }

    @Test
    void entityResolverWrapsDecodedBodyIntoRequestEntity() {
        final ByteBuf payload = Unpooled.wrappedBuffer(new byte[]{1, 2, 3});
        final Jt808Request request = jt808Request(header(0x0200), payload);
        final XtreamExchange exchange = exchange(request);

        final EntityCodec codec = mock(EntityCodec.class);
        final SampleBody body = new SampleBody("body");
        when(codec.decode(org.mockito.ArgumentMatchers.eq(2013), org.mockito.ArgumentMatchers.eq(SampleBody.class), org.mockito.ArgumentMatchers.any(ByteBuf.class)))
                .thenReturn(body);

        final var resolver = new Jt808RequestEntityArgumentResolver(codec);
        @SuppressWarnings("unchecked")
        final Jt808RequestEntity<SampleBody> result = (Jt808RequestEntity<SampleBody>) resolver.resolveArgument(
                param(0, "withEntity", Jt808RequestEntity.class), exchange).block();

        assertSame(body, result.getBody());
        assertEquals("req-1", result.getRequestId());
        assertEquals("trace-1", result.getTraceId());
        assertEquals(Jt808ServerType.INSTRUCTION_SERVER, result.getServerType());
        assertEquals(0x11, result.getCalculatedCheckSum());
        assertEquals(0x22, result.getOriginalCheckSum());
    }

    @Test
    void entityResolverWithByteBufGenericTypeInvokesDecode() {
        // parameterType 是 Jt808RequestEntity，不满足 ByteBuf.class.isAssignableFrom(parameterType)
        // 实际走泛型解码路径：codec.decode(version, ByteBuf.class, slice)
        final ByteBuf payload = Unpooled.wrappedBuffer(new byte[]{9, 8});
        final Jt808Request request = jt808Request(header(0x0200), payload);
        final XtreamExchange exchange = exchange(request);

        final ByteBuf decodedBuf = Unpooled.wrappedBuffer(new byte[]{9, 8});
        final EntityCodec codec = mock(EntityCodec.class);
        when(codec.decode(org.mockito.ArgumentMatchers.eq(2013), org.mockito.ArgumentMatchers.eq(ByteBuf.class), org.mockito.ArgumentMatchers.any(ByteBuf.class)))
                .thenReturn(decodedBuf);

        final var resolver = new Jt808RequestEntityArgumentResolver(codec);
        @SuppressWarnings("unchecked")
        final Jt808RequestEntity<ByteBuf> result = (Jt808RequestEntity<ByteBuf>) resolver.resolveArgument(
                param(0, "withByteBufEntity", Jt808RequestEntity.class), exchange).block();

        assertSame(decodedBuf, result.getBody());
    }

    @Test
    void entityResolverKeepsHeaderFromRequest() {
        final ByteBuf payload = Unpooled.wrappedBuffer(new byte[]{1});
        final Jt808RequestHeader header = header(0x0200);
        final Jt808Request request = jt808Request(header, payload);
        final XtreamExchange exchange = exchange(request);

        final EntityCodec codec = mock(EntityCodec.class);
        when(codec.decode(org.mockito.ArgumentMatchers.eq(2013), org.mockito.ArgumentMatchers.eq(SampleBody.class), org.mockito.ArgumentMatchers.any(ByteBuf.class)))
                .thenReturn(new SampleBody("v"));

        final var resolver = new Jt808RequestEntityArgumentResolver(codec);
        @SuppressWarnings("unchecked")
        final Jt808RequestEntity<SampleBody> result = (Jt808RequestEntity<SampleBody>) resolver.resolveArgument(
                param(0, "withEntity", Jt808RequestEntity.class), exchange).block();

        // header 从 request 复制到 entity
        assertSame(header, result.getHeader());
    }

    @SuppressWarnings("unused")
    private static Mono<Void> unused() {
        return Mono.empty();
    }
}
