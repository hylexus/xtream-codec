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


package io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl;

import io.github.hylexus.xtream.codec.base.web.exception.XtreamBadRequestException;
import io.github.hylexus.xtream.codec.core.EntityCodec;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.response.BuiltinMessage8001;
import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808RequestCombiner;
import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808ResponseEncoder;
import io.github.hylexus.xtream.codec.ext.jt808.codec.impl.DefaultJt808BytesProcessor;
import io.github.hylexus.xtream.codec.ext.jt808.codec.impl.DefaultJt808RequestDecoder;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.boot.properties.XtreamJt808ServerDashboardProperties;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.dto.DecodeMessageDto;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.dto.EncodeMessageDto;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.vo.DecodedMessageVo.SubPackageMetadata;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808MessageEncryptionHandler;
import io.netty.buffer.ByteBufAllocator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class Jt808DashboardCodecServiceTest {
    private static final String FIRST = "7e80012003013912344323001100020001007b02b77e";
    private static final String SECOND = "7e800120020139123443230012000200020000cf7e";

    private final DefaultJt808BytesProcessor bytesProcessor = new DefaultJt808BytesProcessor(ByteBufAllocator.DEFAULT);
    private final Jt808DashboardCodecServiceImpl service = new Jt808DashboardCodecServiceImpl(
            new XtreamJt808ServerDashboardProperties(), EntityCodec.DEFAULT,
            new DefaultJt808RequestDecoder(bytesProcessor, new Jt808MessageEncryptionHandler.NoOps(), mock(Jt808RequestCombiner.class)),
            mock(Jt808ResponseEncoder.class), bytesProcessor
    );

    @Test
    void rejectsLegacyDynamicFieldEncoding() {
        final var request = new EncodeMessageDto()
                .setMessageId(0x0200)
                .setBodyClass("dataField")
                .setBodyData(List.of());

        final var failure = assertThrows(XtreamBadRequestException.class, () -> this.service.encodeWithTracker(request));

        assertEquals(400, failure.getStatus());
        assertEquals("未知实体类: dataField", failure.getDetail());
    }

    @Test
    void decodesCompleteSubPackagesInSequenceOrder() {
        final var result = service.decodeWithTracker(decode(List.of(SECOND, FIRST))).getMultiple();

        assertEquals(List.of("007b02", "0000"), result.getSubPackageMetadata().stream().map(SubPackageMetadata::bodyHexString).toList());
        assertEquals(List.of(1, 2), result.getSubPackageMetadata().stream()
                .map(part -> part.header().getSubPackageProps().currentPackageNo()).toList());
        assertEquals("7e800100050139123443230011007b020000007e", result.getMergedHexString());
        assertTrue(result.getDetails().diagnostics().isEmpty());
    }

    @Test
    void stillShowsRawBytesAndDiagnosticsWhenInspectingOneSubPackage() {
        final var result = service.decodeWithTracker(decode(List.of(FIRST))).getSingle();

        assertEquals(FIRST, result.getRawHexString());
        assertFalse(result.getDetails().diagnostics().isEmpty());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidGroups")
    void rejectsInvalidSubPackageGroups(String diagnostic, List<String> frames) {
        final var failure = assertThrows(XtreamBadRequestException.class, () -> service.decodeWithTracker(decode(frames)));

        assertEquals(400, failure.getStatus());
        assertTrue(failure.getDetail().contains(diagnostic), failure::getDetail);
    }

    static Stream<Arguments> invalidGroups() {
        return Stream.of(
                Arguments.of("分包数量不一致", List.of("7e80012003013912344323001100030001007b02b67e", "7e800120020139123443230012000300020000ce7e")),
                Arguments.of("分包序号", List.of(FIRST, FIRST)),
                Arguments.of("同一组", List.of(FIRST, "7e800120020139123443240012000200020000c87e")),
                Arguments.of("完整报文", List.of(FIRST, "7e800100050139123443230000007b020000837e"))
        );
    }

    private static DecodeMessageDto decode(List<String> frames) {
        return new DecodeMessageDto().setBodyClass(BuiltinMessage8001.class.getName()).setHexString(frames);
    }
}
