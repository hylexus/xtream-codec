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

package io.github.hylexus.xtream.codec.ext.jt808.utils;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Codex (AI)
 */
class JtProtocolUtilsTest {

    // 合法前缀：0x30 0x31 0x63 0x64
    private static final byte[] VALID_PREFIX = {0x30, 0x31, 0x63, 0x64};

    @Test
    void exactPrefixWithNoTrailingBytesIsRecognized() {
        assertTrue(JtProtocolUtils.isAttachmentRequest(Unpooled.wrappedBuffer(VALID_PREFIX)));
    }

    @Test
    void prefixFollowedByAdditionalBytesIsRecognized() {
        final byte[] payload = {0x30, 0x31, 0x63, 0x64, 0x00, 0x01, 0x02};
        assertTrue(JtProtocolUtils.isAttachmentRequest(Unpooled.wrappedBuffer(payload)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    void payloadShorterThanFourBytesIsRejected(int length) {
        final byte[] payload = new byte[length];
        // 长度不足 4，直接返回 false，不访问字节内容
        assertFalse(JtProtocolUtils.isAttachmentRequest(Unpooled.wrappedBuffer(payload)));
    }

    @Test
    void emptyBufferIsRejected() {
        assertFalse(JtProtocolUtils.isAttachmentRequest(Unpooled.EMPTY_BUFFER));
    }

    @Test
    void firstByteMismatchIsRejected() {
        final byte[] payload = {0x00, 0x31, 0x63, 0x64};
        assertFalse(JtProtocolUtils.isAttachmentRequest(Unpooled.wrappedBuffer(payload)));
    }

    @Test
    void secondByteMismatchIsRejected() {
        final byte[] payload = {0x30, 0x00, 0x63, 0x64};
        assertFalse(JtProtocolUtils.isAttachmentRequest(Unpooled.wrappedBuffer(payload)));
    }

    @Test
    void thirdByteMismatchIsRejected() {
        final byte[] payload = {0x30, 0x31, 0x00, 0x64};
        assertFalse(JtProtocolUtils.isAttachmentRequest(Unpooled.wrappedBuffer(payload)));
    }

    @Test
    void fourthByteMismatchIsRejected() {
        final byte[] payload = {0x30, 0x31, 0x63, 0x00};
        assertFalse(JtProtocolUtils.isAttachmentRequest(Unpooled.wrappedBuffer(payload)));
    }

    @Test
    void regularJt808PayloadIsRejected() {
        // 一条典型 JT/T 808 注册消息的前 4 字节
        final byte[] payload = {0x7e, 0x01, 0x00, 0x2f};
        assertFalse(JtProtocolUtils.isAttachmentRequest(Unpooled.wrappedBuffer(payload)));
    }
}
