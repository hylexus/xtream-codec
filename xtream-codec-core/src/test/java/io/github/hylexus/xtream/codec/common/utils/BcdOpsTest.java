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

package io.github.hylexus.xtream.codec.common.utils;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * @author Codex (AI)
 */
class BcdOpsTest {

    // ---- decodeBcd8421AsString (ByteBuf) ----

    @ParameterizedTest
    @CsvSource({
            "012345678901, 01 23 45 67 89 01",
            "000000000000, 00 00 00 00 00 00",
            "999999999999, 99 99 99 99 99 99",
            "132800,       13 28 00",
    })
    void decodeByteBufRoundTrip(String expected, String hexBytes) {
        final byte[] bytes = hexToBytes(hexBytes);
        final ByteBuf buf = Unpooled.wrappedBuffer(bytes);
        assertEquals(expected, BcdOps.decodeBcd8421AsString(buf, bytes.length));
    }

    @Test
    void decodeByteBufSingleByte() {
        // 0x12 → "12"（高半字节 1，低半字节 2）
        final ByteBuf buf = Unpooled.wrappedBuffer(new byte[]{0x12});
        assertEquals("12", BcdOps.decodeBcd8421AsString(buf, 1));
    }

    // ---- decodeBcd8421AsString (byte[]) ----

    @Test
    void decodeByteArrayWithRangeRoundTrip() {
        // 整个数组
        final byte[] input = {0x01, 0x23, 0x45};
        assertEquals("012345", BcdOps.decodeBcd8421AsString(input, 0, input.length));
    }

    @Test
    void decodeByteArrayPartialRange() {
        final byte[] input = {0x01, 0x23, 0x45, 0x67};
        // 只取中间两字节
        assertEquals("2345", BcdOps.decodeBcd8421AsString(input, 1, 3));
    }

    // ---- encodeBcd8421StringIntoByteBuf ----

    @ParameterizedTest
    @CsvSource({
            "012345678901, 01 23 45 67 89 01",
            "000000000000, 00 00 00 00 00 00",
            "13280,        01 32 80",
    })
    void encodeByteBufRoundTrip(String input, String expectedHex) {
        final ByteBuf target = Unpooled.buffer();
        BcdOps.encodeBcd8421StringIntoByteBuf(input, target);
        assertArrayEquals(hexToBytes(expectedHex), readBytes(target));
    }

    @Test
    void encodeOddLengthStringIsPaddedWithLeadingZero() {
        // 奇数位在高半字节补 0
        final ByteBuf target = Unpooled.buffer();
        BcdOps.encodeBcd8421StringIntoByteBuf("5", target);
        assertArrayEquals(new byte[]{0x05}, readBytes(target));
    }

    // ---- encodeBcd8421AsBytes ----

    @Test
    void encodeBytesRoundTrip() {
        final byte[] result = BcdOps.encodeBcd8421AsBytes("012345678901");
        assertArrayEquals(new byte[]{0x01, 0x23, 0x45, 0x67, (byte) 0x89, 0x01}, result);
    }

    @Test
    void encodeAndDecodeBytesAreInverses() {
        final String original = "012345678901";
        final byte[] encoded = BcdOps.encodeBcd8421AsBytes(original);
        assertEquals(original, BcdOps.decodeBcd8421AsString(encoded, 0, encoded.length));
    }

    @Test
    void encodeBytesOddLengthIsPadded() {
        // "9" → "09" → 0x09
        final byte[] result = BcdOps.encodeBcd8421AsBytes("9");
        assertArrayEquals(new byte[]{0x09}, result);
    }

    // ---- bcd2StringV2 ----

    @Test
    void bcd2StringV2MatchesDecodeV1() {
        final byte[] bytes = {0x01, 0x23, 0x45, 0x67, (byte) 0x89, 0x01};
        final String v1 = BcdOps.decodeBcd8421AsString(bytes, 0, bytes.length);
        final String v2 = BcdOps.bcd2StringV2(bytes);
        assertEquals(v1, v2);
    }

    @Test
    void bcd2StringV2WithRange() {
        final byte[] bytes = {0x01, 0x23, 0x45, 0x67};
        assertEquals("2345", BcdOps.bcd2StringV2(bytes, 1, 3));
    }

    // ---- ByteBuf/ByteArray 往返 ----

    @Test
    void encodeThenDecodeViaByteArrayIsIdentity() {
        final String[] samples = {"000000000000", "139012345678", "13800138000"};
        for (final String s : samples) {
            final byte[] encoded = BcdOps.encodeBcd8421AsBytes(s);
            final String decoded = BcdOps.bcd2StringV2(encoded);
            assertEquals(s.length() % 2 == 0 ? s : "0" + s, decoded);
        }
    }

    // ---- 辅助方法 ----

    private static byte[] hexToBytes(String hex) {
        final String[] parts = hex.trim().split("\\s+");
        final byte[] result = new byte[parts.length];
        for (int i = 0; i < parts.length; i++) {
            result[i] = (byte) Integer.parseInt(parts[i], 16);
        }
        return result;
    }

    private static byte[] readBytes(ByteBuf buf) {
        final byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        return bytes;
    }
}
