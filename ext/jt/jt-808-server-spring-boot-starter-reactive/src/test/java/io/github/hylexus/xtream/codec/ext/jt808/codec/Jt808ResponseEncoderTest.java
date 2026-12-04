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

package io.github.hylexus.xtream.codec.ext.jt808.codec;

import io.github.hylexus.xtream.codec.common.utils.FormatUtils;
import io.github.hylexus.xtream.codec.common.utils.XtreamBytes;
import io.github.hylexus.xtream.codec.core.EntityCodec;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.response.BuiltinMessage8001;
import io.github.hylexus.xtream.codec.ext.jt808.codec.impl.DefaultJt808BytesProcessor;
import io.github.hylexus.xtream.codec.ext.jt808.codec.impl.DefaultJt808ResponseEncoder;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808MessageDescriber;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808MessageEncryptionHandler;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ProtocolVersion;
import io.github.hylexus.xtream.codec.ext.jt808.spec.impl.DefaultJt808FlowIdGenerator;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.Unpooled;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@NullMarked
class Jt808ResponseEncoderTest {

    // 如果是 Spring 环境，可以直接注入 Jt808ResponseEncoder
    Jt808ResponseEncoder responseEncoder;

    @BeforeEach
    void setUp() {
        final ByteBufAllocator byteBufAllocator = ByteBufAllocator.DEFAULT;
        this.responseEncoder = new DefaultJt808ResponseEncoder(
                byteBufAllocator,
                // 流水号生成器(每次都返回0，方便测试)
                increment -> 0,
                EntityCodec.DEFAULT,
                new DefaultJt808BytesProcessor(byteBufAllocator),
                new Jt808MessageEncryptionHandler.NoOps()
        );
    }

    @Test
    void test() {
        final BuiltinMessage8001 entity = createEntity();
        final Jt808MessageDescriber describer = new Jt808MessageDescriber(
                // 消息头中的消息ID
                0x8001,
                // 协议版本
                Jt808ProtocolVersion.VERSION_2013,
                // 终端手机号或设备ID
                "013912344323"
        );
        // 可以手动指定流水号，默认使用 DefaultJt808ResponseEncoder.flowIdGenerator 生成流水号
        // describer.flowId(1);
        // 可以手动指定流水号生成器，默认使用 DefaultJt808ResponseEncoder.flowIdGenerator
        // describer.flowIdGenerator(increment -> 1);

        final ByteBuf buffer = responseEncoder.encode(entity, describer);
        try {
            final String hexString = FormatUtils.toHexString(buffer);
            assertEquals("7e800100050139123443230000007b020000837e", hexString);
        } finally {
            XtreamBytes.releaseBuf(buffer);
        }
    }

    @Test
    void exactLimitKeepsTheReadableBodyInOneFrame() {
        assertFrame("7e8300000801391234432312347d017d02223344556677c17e", "7d7e223344556677",
                describer().flowId(0x1234));
    }

    @Test
    void oneMoreByteSplitsReadableBodyAndWrapsFlowIds() {
        assertFrame("7e83002004013912344323ffff000300017d017d022233c97e"
                        + "7e8300200401391234432300000003000244556677d87e"
                        + "7e8300200101391234432300010003000388557e",
                "7d7e22334455667788", describer().flowIdGenerator(new DefaultJt808FlowIdGenerator(0xffff)));
    }

    @Test
    void releasesBodyWhenPackageLimitLeavesNoRoomForASubPackageBody() {
        final var body = XtreamBytes.byteBufFromHexString(ByteBufAllocator.DEFAULT, "7d7e22334455667788");
        try {
            assertThrows(IllegalArgumentException.class, () -> responseEncoder.encode(body, describer().maxPackageSize(19)));
            assertEquals(0, body.refCnt());
        } finally {
            XtreamBytes.releaseBuf(body);
        }
    }

    @Test
    void failureInSecondFrameReleasesPreviousFrameAndBody() {
        final var allocator = ByteBufAllocator.DEFAULT;
        final var failure = new IllegalStateException("第二个分包加密失败");
        final var calls = new AtomicInteger();
        final var encoder = new DefaultJt808ResponseEncoder(allocator, new DefaultJt808FlowIdGenerator(),
                EntityCodec.DEFAULT, new DefaultJt808BytesProcessor(allocator), new Jt808MessageEncryptionHandler.NoOps() {
                    @Override
                    public ByteBuf encryptResponseBody(Jt808MessageDescriber describer, ByteBuf plaintextBody) {
                        if (calls.incrementAndGet() == 2) {
                            throw failure;
                        }
                        return plaintextBody;
                    }
                });
        final var body = XtreamBytes.byteBufFromHexString(allocator, "7d7e22334455667788");
        try {
            assertSame(failure, assertThrows(IllegalStateException.class, () -> encoder.encode(body.retain(), describer())));
            assertEquals(2, calls.get());
            assertEquals(1, body.refCnt());
            assertEquals("7d7e22334455667788", FormatUtils.toHexString(body));
        } finally {
            if (body.refCnt() > 0) {
                body.release(body.refCnt());
            }
        }
    }

    @Test
    void framesAndReleasesReplacementCiphertext() {
        final var allocator = ByteBufAllocator.DEFAULT;
        final ByteBuf plaintext = Unpooled.buffer(2).writeShort(0x1122);
        final ByteBuf ciphertext = Unpooled.buffer(3);
        final var encoder = new DefaultJt808ResponseEncoder(allocator, new DefaultJt808FlowIdGenerator(),
                EntityCodec.DEFAULT, new DefaultJt808BytesProcessor(allocator) {
                    @Override
                    public ByteBuf doEscapeForSend(ByteBuf packet) {
                        assertEquals(packet.writerIndex(), packet.capacity(), "组包只应占用头部、正文和校验码的实际长度");
                        return super.doEscapeForSend(packet);
                    }
                }, new Jt808MessageEncryptionHandler.NoOps() {
                    @Override
                    public ByteBuf encryptResponseBody(Jt808MessageDescriber describer, ByteBuf plaintextBody) {
                        assertSame(plaintext, plaintextBody);
                        ciphertext.writeByte(0x7e).writeBytes(plaintextBody);
                        plaintextBody.release();
                        return ciphertext;
                    }
                });
        try {
            final ByteBuf frame = encoder.encode(plaintext, describer().flowId(0x1234).encryptionType((byte) 2));
            try {
                assertEquals("7e8300080301391234432312347d0211229d7e", FormatUtils.toHexString(frame));
                assertEquals(0, plaintext.refCnt());
                assertTrue(ciphertext.refCnt() > 0);
            } finally {
                frame.release();
            }
            assertEquals(0, ciphertext.refCnt());
        } finally {
            XtreamBytes.releaseBuf(ciphertext);
            XtreamBytes.releaseBuf(plaintext);
        }
    }

    @Test
    void headerEncodingFailureReleasesHeaderAndBody() {
        final var allocator = mock(ByteBufAllocator.class);
        final ByteBuf header = Unpooled.buffer(2, 2);
        final ByteBuf body = Unpooled.buffer(1).writeByte(0x42);
        final var packet = ByteBufAllocator.DEFAULT.compositeBuffer();
        try {
            when(allocator.buffer()).thenReturn(header);
            when(allocator.compositeBuffer(3)).thenReturn(packet);
            final var encoder = new DefaultJt808ResponseEncoder(allocator, new DefaultJt808FlowIdGenerator(),
                    EntityCodec.DEFAULT, new DefaultJt808BytesProcessor(allocator), new Jt808MessageEncryptionHandler.NoOps());

            assertThrows(IndexOutOfBoundsException.class, () -> encoder.encode(body, describer()));
            assertEquals(0, header.refCnt());
            assertEquals(0, body.refCnt());
            assertEquals(0, packet.refCnt());
        } finally {
            XtreamBytes.releaseBuf(packet);
            XtreamBytes.releaseBuf(header);
            XtreamBytes.releaseBuf(body);
        }
    }

    @Test
    void escapeResultAllocationFailureReleasesPacketAndEscapeComponents() {
        final var allocator = mock(ByteBufAllocator.class, delegatesTo(ByteBufAllocator.DEFAULT));
        final var packet = ByteBufAllocator.DEFAULT.compositeBuffer(3);
        final var escapeAllocator = mock(ByteBufAllocator.class);
        final var failure = new IllegalStateException("分配转义结果失败");
        final ByteBuf body = Unpooled.wrappedBuffer(new byte[]{0x11, 0x7d, 0x22, 0x7e, 0x33});
        final ByteBuf firstEscape = Unpooled.buffer(2);
        final ByteBuf secondEscape = Unpooled.buffer(2);
        try {
            doReturn(packet).when(allocator).compositeBuffer(3);
            when(escapeAllocator.buffer()).thenReturn(firstEscape, secondEscape);
            when(escapeAllocator.compositeBuffer(anyInt())).thenThrow(failure);
            final var encoder = new DefaultJt808ResponseEncoder(allocator, new DefaultJt808FlowIdGenerator(),
                    EntityCodec.DEFAULT, new DefaultJt808BytesProcessor(escapeAllocator), new Jt808MessageEncryptionHandler.NoOps());

            assertSame(failure, assertThrows(IllegalStateException.class, () -> encoder.encode(body, describer().flowId(0x1234))));
            assertAll(
                    () -> assertEquals(0, packet.refCnt(), "原包"),
                    () -> assertEquals(0, body.refCnt(), "正文"),
                    () -> assertEquals(0, firstEscape.refCnt(), "第一个替换组件"),
                    () -> assertEquals(0, secondEscape.refCnt(), "第二个替换组件")
            );
        } finally {
            if (packet.refCnt() > 0) {
                packet.release(packet.refCnt());
            }
            XtreamBytes.releaseBuf(body);
            XtreamBytes.releaseBuf(firstEscape);
            XtreamBytes.releaseBuf(secondEscape);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void frameEndAllocationFailureReleasesEscapeResultAndFirstDelimiter(boolean escaped) {
        final var allocator = mock(ByteBufAllocator.class, delegatesTo(ByteBufAllocator.DEFAULT));
        final var failure = new IllegalStateException("分配帧尾分隔符失败");
        final ByteBuf body = Unpooled.buffer(1).writeByte(escaped ? 0x7e : 0x11);
        final ByteBuf firstDelimiter = Unpooled.buffer(1);
        final List<ByteBuf> packets = new ArrayList<>();
        try {
            doReturn(firstDelimiter).doThrow(failure).when(allocator).buffer(1);
            final var processor = new DefaultJt808BytesProcessor(allocator) {
                @Override
                public ByteBuf doEscapeForSend(ByteBuf packet) {
                    packets.add(packet);
                    final ByteBuf result = super.doEscapeForSend(packet);
                    packets.add(result);
                    return result;
                }
            };
            final var encoder = new DefaultJt808ResponseEncoder(allocator, new DefaultJt808FlowIdGenerator(),
                    EntityCodec.DEFAULT, processor, new Jt808MessageEncryptionHandler.NoOps());

            assertSame(failure, assertThrows(IllegalStateException.class, () -> encoder.encode(body, describer().flowId(0x1234))));
            assertEquals(2, packets.size());
            final ByteBuf packet = packets.getFirst();
            final ByteBuf escapeResult = packets.getLast();
            if (escaped) {
                assertNotSame(packet, escapeResult);
            } else {
                assertSame(packet, escapeResult);
            }
            assertAll(
                    () -> assertEquals(0, escapeResult.refCnt(), "转义结果"),
                    () -> assertEquals(0, packet.refCnt(), "原包"),
                    () -> assertEquals(0, body.refCnt(), "正文"),
                    () -> assertEquals(0, firstDelimiter.refCnt(), "帧首分隔符")
            );
        } finally {
            packets.reversed().forEach(XtreamBytes::releaseBuf);
            XtreamBytes.releaseBuf(firstDelimiter);
            XtreamBytes.releaseBuf(body);
        }
    }

    private void assertFrame(String expected, String payload, Jt808MessageDescriber describer) {
        final var body = XtreamBytes.byteBufFromHexString(ByteBufAllocator.DEFAULT, "abcd" + payload);
        try {
            body.skipBytes(2);
            final ByteBuf frame = this.responseEncoder.encode(body.retain(), describer);
            try {
                assertEquals(expected, FormatUtils.toHexString(frame));
            } finally {
                frame.release();
            }
            assertEquals(1, body.refCnt());
            assertEquals(payload, FormatUtils.toHexString(body));
        } finally {
            if (body.refCnt() > 0) {
                body.release(body.refCnt());
            }
        }
    }

    private static Jt808MessageDescriber describer() {
        return new Jt808MessageDescriber(0x8300, Jt808ProtocolVersion.VERSION_2013, "013912344323")
                .maxPackageSize(23);
    }

    private static BuiltinMessage8001 createEntity() {
        return new BuiltinMessage8001()
                // 应答流水号; 对应终端消息的流水号
                .setClientFlowId(123)
                // 应答id; 对应终端消息的ID
                .setClientMessageId(0x0200)
                // 结果; 0:成功/确认; 1:失败; 2:消息有误; 3:不支持; 4:报警处理确认
                .setResult((short) 0);
    }

}
