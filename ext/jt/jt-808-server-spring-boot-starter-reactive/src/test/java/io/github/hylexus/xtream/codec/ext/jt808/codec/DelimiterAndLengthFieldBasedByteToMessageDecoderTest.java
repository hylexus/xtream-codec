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

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DelimiterAndLengthFieldBasedByteToMessageDecoderTest {

    private static final int ATTACHMENT_HEADER_SIZE = 62;

    private final EmbeddedChannel channel = new EmbeddedChannel(
            new DelimiterAndLengthFieldBasedByteToMessageDecoder(1024, 2048));

    @AfterEach
    void releaseFrames() {
        this.channel.finishAndReleaseAll();
    }

    @Test
    void waitsForCompleteAttachmentAcrossPrefixLengthAndBodyReads() {
        final byte[] attachment = attachmentFrame();
        int start = 0;
        for (int end : new int[]{1, 3, 59, 61, ATTACHMENT_HEADER_SIZE + 2}) {
            assertFalse(this.channel.writeInbound(Unpooled.wrappedBuffer(Arrays.copyOfRange(attachment, start, end))));
            assertNull(this.channel.readInbound());
            start = end;
        }

        assertTrue(this.channel.writeInbound(Unpooled.wrappedBuffer(Arrays.copyOfRange(attachment, start, attachment.length))));
        this.assertNextFrame(attachment);
        assertNull(this.channel.readInbound());
    }

    @Test
    void readsCommandAttachmentAndCommandInArrivalOrder() {
        final byte[] command1 = ByteBufUtil.decodeHexDump("00020000013912344329000177");
        final byte[] command2 = ByteBufUtil.decodeHexDump("00020000013912344329000274");
        final byte[] attachment = attachmentFrame();
        final ByteBuf input = Unpooled.buffer()
                .writeByte(0x7e).writeBytes(command1).writeByte(0x7e)
                .writeBytes(attachment)
                .writeByte(0x7e).writeBytes(command2).writeByte(0x7e);

        assertTrue(this.channel.writeInbound(input));
        this.assertNextFrame(command1);
        this.assertNextFrame(attachment);
        this.assertNextFrame(command2);
        assertNull(this.channel.readInbound());
        assertEquals(0, input.refCnt());
    }

    @Test
    void releasesIncompleteAttachmentOnChannelClose() {
        final byte[] attachment = attachmentFrame();
        final ByteBuf partial = Unpooled.directBuffer(attachment.length - 1)
                .writeBytes(attachment, 0, attachment.length - 1);

        assertFalse(this.channel.writeInbound(partial));
        assertEquals(1, partial.refCnt());
        assertFalse(this.channel.finish());

        assertNull(this.channel.readInbound());
        assertEquals(0, partial.refCnt());
    }

    private void assertNextFrame(byte[] expected) {
        ByteBuf frame = Objects.requireNonNull(this.channel.readInbound());
        // TCP 入站处理器会跳过首个分隔符产生的空帧。
        while (!frame.isReadable()) {
            frame.release();
            frame = Objects.requireNonNull(this.channel.readInbound());
        }
        try {
            assertArrayEquals(expected, ByteBufUtil.getBytes(frame));
        } finally {
            frame.release();
        }
    }

    private static byte[] attachmentFrame() {
        final byte[] data = ByteBufUtil.decodeHexDump("007e7d01ff");
        return ByteBuffer.allocate(ATTACHMENT_HEADER_SIZE + data.length)
                .putInt(0x30316364).position(ATTACHMENT_HEADER_SIZE - Integer.BYTES)
                .putInt(data.length).put(data).array();
    }
}
