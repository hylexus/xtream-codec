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

import io.github.hylexus.xtream.codec.common.utils.FormatUtils;
import io.github.hylexus.xtream.codec.common.utils.XtreamBytes;
import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808BytesProcessor;
import io.github.hylexus.xtream.codec.ext.jt808.exception.Jt808MessageEscapeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author hylexus
 */
class DefaultJt808BytesProcessorTest {
    Jt808BytesProcessor jt808BytesProcessor;
    ByteBufAllocator allocator = ByteBufAllocator.DEFAULT;

    @BeforeEach
    void setUp() {
        this.jt808BytesProcessor = new DefaultJt808BytesProcessor(allocator);
    }

    @Test
    public void testDoEscapeForReceive() {
        assertEquals("00000000", escapeForReceive("00000000"));

        assertEquals("7e0000", escapeForReceive("7d020000"));

        assertEquals("7e7d", escapeForReceive("7d027d01"));

        assertEquals("7e000102037e04057d", escapeForReceive("7d02000102037d0204057d01"));

        assertEquals("0102000102037e04057e09097d7e01", escapeForReceive("0102000102037d0204057d0209097d017d0201"));

        assertEquals("7e00000000", escapeForReceive("7d0200000000"));

        assertEquals("7d2200000000", escapeForReceive("7d2200000000"));
    }

    @Test
    public void testDoEscapeForSend() {
        assertEquals("00000000", escapeForSend("00000000"));

        assertEquals("7d020000", escapeForSend("7e0000"));

        assertEquals("7d027d01", escapeForSend("7e7d"));

        assertEquals("7d02000102037d0204057d01", escapeForSend("7e000102037e04057d"));

        assertEquals("0102000102037d0204057d0209097d017d0201", escapeForSend("0102000102037e04057e09097d7e01"));

        assertEquals("7d0200000000", escapeForSend("7e00000000"));

        assertEquals("7d012200000000", escapeForSend("7d2200000000"));
    }

    @ParameterizedTest
    @CsvSource({
            "true, 7d7e117d02227d01, 6, 117e22",
            "false, 7e7d117e227d, 5, 117d0222",
            "true, 7d0211227d01, 4, 1122",
            "false, 7d7e11227e, 4, 1122",
    })
    void escapesOnlyReadableBytes(boolean receive, String hex, int end, String expected) {
        final ByteBuf payload = Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex)).setIndex(2, end);
        try {
            final ByteBuf result = receive
                    ? this.jt808BytesProcessor.doEscapeForReceive(payload)
                    : this.jt808BytesProcessor.doEscapeForSend(payload.retain());
            try {
                assertEquals(expected, FormatUtils.toHexString(result));
                assertEquals(2, payload.readerIndex());
                assertEquals(end, payload.writerIndex());
            } finally {
                result.release();
            }
            assertEquals(1, payload.refCnt());
        } finally {
            if (payload.refCnt() > 0) {
                payload.release(payload.refCnt());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 8})
    void rejectsTrailingEscapeMarkerWithinReadableBytes(int capacity) {
        final ByteBuf payload = Unpooled.buffer(capacity, capacity).writeZero(capacity).clear().writeInt(0x117d027d);
        try {
            assertThrows(Jt808MessageEscapeException.class, () -> this.jt808BytesProcessor.doEscapeForReceive(payload).release());
            assertEquals(1, payload.refCnt());
            assertEquals("117d027d", FormatUtils.toHexString(payload));
        } finally {
            if (payload.refCnt() > 0) {
                payload.release(payload.refCnt());
            }
        }
    }

    @Test
    void receiveAllocationFailureReleasesTemporaryComponents() {
        final var allocator = mock(ByteBufAllocator.class);
        final var processor = new DefaultJt808BytesProcessor(allocator);
        final var failure = new IllegalStateException("分配反转义结果失败");
        final ByteBuf payload = Unpooled.wrappedBuffer(HexFormat.of().parseHex("117d01227d0233"));
        final ByteBuf first = Unpooled.buffer(1);
        final ByteBuf second = Unpooled.buffer(1);
        try {
            when(allocator.buffer()).thenReturn(first, second);
            when(allocator.compositeBuffer(anyInt())).thenThrow(failure);

            assertSame(failure, assertThrows(IllegalStateException.class, () -> processor.doEscapeForReceive(payload)));
            assertAll(
                    () -> assertEquals(1, payload.refCnt(), "原始报文"),
                    () -> assertEquals(0, first.refCnt(), "第一个还原组件"),
                    () -> assertEquals(0, second.refCnt(), "第二个还原组件")
            );
            assertEquals("117d01227d0233", FormatUtils.toHexString(payload));
        } finally {
            if (payload.refCnt() > 0) {
                payload.release(payload.refCnt());
            }
            XtreamBytes.releaseBuf(first);
            XtreamBytes.releaseBuf(second);
        }
    }

    @Test
    void checksumPreservesIndicesAndReaderMark() {
        final ByteBuf payload = Unpooled.wrappedBuffer(HexFormat.of().parseHex("aabb1122cc"))
                .setIndex(1, 4).markReaderIndex().skipBytes(1);
        try {
            assertEquals(0x33, this.jt808BytesProcessor.calculateCheckSum(payload));
            assertEquals(2, payload.readerIndex());
            assertEquals(4, payload.writerIndex());
            payload.resetReaderIndex();
            assertEquals(1, payload.readerIndex());
        } finally {
            payload.release();
        }
    }

    String escapeForReceive(String hex) {
        final ByteBuf payload = XtreamBytes.byteBufFromHexString(allocator, hex);
        final ByteBuf byteBuf = this.jt808BytesProcessor.doEscapeForReceive(payload);
        try {
            return FormatUtils.toHexString(byteBuf);
        } finally {
            XtreamBytes.releaseBuf(byteBuf);
            XtreamBytes.releaseBuf(payload);
            assertEquals(0, payload.refCnt());
            assertEquals(0, byteBuf.refCnt());
        }
    }

    String escapeForSend(String hex) {
        final ByteBuf payload = XtreamBytes.byteBufFromHexString(allocator, hex);
        final ByteBuf byteBuf = this.jt808BytesProcessor.doEscapeForSend(payload);
        try {
            return FormatUtils.toHexString(byteBuf);
        } finally {
            XtreamBytes.releaseBuf(byteBuf);
            XtreamBytes.releaseBuf(payload);
            assertEquals(0, payload.refCnt());
            assertEquals(0, byteBuf.refCnt());
        }
    }
}
