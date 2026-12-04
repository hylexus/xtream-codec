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
import io.github.hylexus.xtream.codec.common.utils.XtreamUtils;
import io.github.hylexus.xtream.codec.ext.jt808.spec.*;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamRequest;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.Unpooled;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import reactor.netty.NettyInbound;

import java.time.Duration;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@NullMarked
class DefaultJt808RequestDecoderTest {
    final ByteBufAllocator allocator = XtreamUtils.DEFAULT_BUFFER_FACTORY;
    NettyInbound nettyInbound;
    DefaultJt808RequestDecoder decoder;

    @BeforeEach
    void setUp() {
        this.nettyInbound = mock(NettyInbound.class);
        when(nettyInbound.withConnection(any())).thenReturn(nettyInbound);
        this.decoder = new DefaultJt808RequestDecoder(new DefaultJt808BytesProcessor(allocator), new Jt808MessageEncryptionHandler.NoOps(), new DefaultJt808RequestCombiner(allocator, 100, Duration.ofSeconds(100)));
    }

    @Test
    void test() {
        final String hexString = "02004086010000000001893094655200E4000000000000000101D907F2073D336C000000000000211124114808010400000026030200003001153101002504000000001404000000011504000000FA160400000000170200001803000000EA10FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF02020000EF0400000000F31B01711800000000000000000000000000000000000000000000000056";
        final Jt808Request request = doDecode(hexString);
        assertEquals(0x0200, request.header().messageId());
        assertEquals(Jt808ProtocolVersion.VERSION_2019, request.header().version());
        assertEquals("00000000018930946552", request.header().terminalId());
        assertEquals(228, request.header().flowId());
        final Jt808RequestHeader.Jt808MessageBodyProps bodyProps = request.header().messageBodyProps();
        assertEquals(16518, bodyProps.intValue());
        assertEquals(134, bodyProps.messageBodyLength());
        assertFalse(bodyProps.hasSubPackage());
        assertEquals(0, bodyProps.encryptionType());
    }

    @ParameterizedTest
    @CsvSource({
            "020008030139123443231234aa1122c8, 1122",
            "020008030139123443231234aa7d0222a7, 7e22",
    })
    void usesOriginalHeaderLengthWhenDecryptionConsumesAndReplacesBody(String frameHex, String plaintextHex) {
        final ByteBuf frame = Unpooled.wrappedBuffer(HexFormat.of().parseHex(frameHex));
        final ByteBuf plaintext = Unpooled.buffer(2);
        final var decryptingDecoder = new DefaultJt808RequestDecoder(new DefaultJt808BytesProcessor(allocator),
                new Jt808MessageEncryptionHandler.NoOps() {
                    @Override
                    public ByteBuf decryptRequestBody(Jt808RequestHeader header, ByteBuf body) {
                        assertEquals(3, header.messageBodyLength());
                        assertEquals(2, header.messageBodyProps().encryptionType());
                        assertEquals(0xaa, body.readUnsignedByte());
                        plaintext.writeBytes(body, body.readerIndex(), body.readableBytes());
                        body.release();
                        return plaintext;
                    }
                }, new DefaultJt808RequestCombiner(allocator, 100, Duration.ofSeconds(100)));
        try {
            final Jt808Request request = decryptingDecoder.decode(Jt808ServerType.INSTRUCTION_SERVER, "encrypted-request",
                    allocator, nettyInbound, XtreamRequest.Type.TCP, frame, null, null);
            try {
                assertSame(plaintext, request.payload());
                assertEquals(plaintextHex, FormatUtils.toHexString(request.payload()));
                assertEquals(2, request.header().messageBodyLength());
                assertEquals(0x1234, request.header().flowId());
                assertEquals(1, frame.refCnt());
                assertEquals(frameHex, FormatUtils.toHexString(frame));
            } finally {
                request.release();
            }
            assertEquals(0, plaintext.refCnt());
        } finally {
            XtreamBytes.releaseBuf(frame);
            XtreamBytes.releaseBuf(plaintext);
        }
    }

    private Jt808Request doDecode(String hexString) {
        final ByteBuf payload = XtreamBytes.byteBufFromHexString(allocator, hexString);
        return decoder.decode(Jt808ServerType.INSTRUCTION_SERVER, null, allocator, nettyInbound, XtreamRequest.Type.TCP, payload, null, null);
    }
}
