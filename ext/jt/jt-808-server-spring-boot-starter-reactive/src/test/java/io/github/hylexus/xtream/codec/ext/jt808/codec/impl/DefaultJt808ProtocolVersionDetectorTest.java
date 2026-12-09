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

import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808ProtocolVersionDetector;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ProtocolVersion;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestHeader;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * @author Codex (AI)
 */
class DefaultJt808ProtocolVersionDetectorTest {

    private final Jt808ProtocolVersionDetector detector = new DefaultJt808ProtocolVersionDetector();

    /** 构造仅含版本标识和消息体长度的 MessageBodyProps。 */
    private static Jt808RequestHeader.Jt808MessageBodyProps props(int versionIdentifier, int bodyLength) {
        return Jt808RequestHeader.Jt808MessageBodyProps.newBuilder()
                .versionIdentifier(versionIdentifier)
                .messageBodyLength(bodyLength)
                .build();
    }

    @Test
    void version2019IsDetectedWhenVersionIdentifierIsSetAndByteFourMatches() {
        // getByte(4) == VERSION_2019.versionBit() == 1
        final ByteBuf buf = Unpooled.wrappedBuffer(new byte[]{0, 0, 0, 0, 1, 0});
        assertEquals(Jt808ProtocolVersion.VERSION_2019, this.detector.detectVersion(0x0200, props(1, 10), buf));
    }

    @Test
    void unknownVersionBitThrowsWhenVersionIdentifierIsSet() {
        // getByte(4) == 5，不是任何已知版本 bit，应抛出异常
        final ByteBuf buf = Unpooled.wrappedBuffer(new byte[]{0, 0, 0, 0, 5, 0});
        assertThrows(IllegalArgumentException.class,
                () -> this.detector.detectVersion(0x0200, props(1, 10), buf));
    }

    @ParameterizedTest
    @CsvSource({"38", "50", "1023"})
    void registrationMessageWithBodyLengthOver37Returns2013(int bodyLength) {
        // 0x0100 == 终端注册，消息体长度 > 37 → 2013 版
        final ByteBuf buf = Unpooled.wrappedBuffer(new byte[8]);
        assertEquals(Jt808ProtocolVersion.VERSION_2013, this.detector.detectVersion(0x0100, props(0, bodyLength), buf));
    }

    @ParameterizedTest
    @CsvSource({"37", "0", "10"})
    void registrationMessageWithBodyLength37OrLessReturns2011(int bodyLength) {
        // 0x0100 == 终端注册，消息体长度 <= 37 → 2011 版
        final ByteBuf buf = Unpooled.wrappedBuffer(new byte[8]);
        assertEquals(Jt808ProtocolVersion.VERSION_2011, this.detector.detectVersion(0x0100, props(0, bodyLength), buf));
    }

    @ParameterizedTest
    @CsvSource({"0x0200", "0x0102", "0x8001"})
    void nonRegistrationMessageDefaultsTo2013(String hexId) {
        // 非注册消息且无版本标识，一律视为 2013 版
        final ByteBuf buf = Unpooled.wrappedBuffer(new byte[8]);
        assertEquals(Jt808ProtocolVersion.VERSION_2013,
                this.detector.detectVersion(Integer.decode(hexId), props(0, 20), buf));
    }

    @Test
    void defaultSingletonInstanceIsOperational() {
        final ByteBuf buf = Unpooled.wrappedBuffer(new byte[8]);
        assertEquals(Jt808ProtocolVersion.VERSION_2013,
                Jt808ProtocolVersionDetector.DEFAULT.detectVersion(0x0200, props(0, 20), buf));
    }
}
