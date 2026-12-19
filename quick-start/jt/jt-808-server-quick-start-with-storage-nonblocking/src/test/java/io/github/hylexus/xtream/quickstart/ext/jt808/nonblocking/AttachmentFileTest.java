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

package io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking;

import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.*;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestEntity;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestHeader;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ServerType;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.handler.AttachmentFileHandler;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.service.AttachmentFileService;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.service.AttachmentInfoService;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.service.ObjectStorageService;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class AttachmentFileTest {
    private static final String NAME = "../test.png";
    private final ObjectStorageService storage = mock(ObjectStorageService.class);
    private final AttachmentInfoService info = mock(AttachmentInfoService.class);
    private final Jt808Request request = mock(Jt808Request.class);
    private AttachmentFileService files;
    private Path path;

    @BeforeEach
    void start(@TempDir Path directory) throws IOException {
        final Jt808RequestHeader header = mock(Jt808RequestHeader.class);
        when(header.terminalId()).thenReturn("123");
        when(this.request.header()).thenReturn(header);
        when(this.request.serverType()).thenReturn(Jt808ServerType.ATTACHMENT_SERVER);
        this.files = new AttachmentFileService(directory, this.storage, this.info);
        final var item = new BuiltinMessage1210.AttachmentItem().setFileName(NAME).setFileSize(4);
        this.files.register("123", new BuiltinMessage1210().setAttachmentItemList(List.of(item)));
        this.files.start("123", new BuiltinMessage1211().setFileName(NAME).setFileSize(4)).block();
        try (final var paths = Files.list(directory)) {
            this.path = paths.findFirst().orElseThrow();
        }
        assertThat(this.path.getFileName().toString()).doesNotContain("test.png");
        this.write(2, new byte[]{3, 4});
        when(this.storage.upload(any(), any(), any())).thenReturn(Mono.empty());
        when(this.info.saveAlarmInfo(any(), any(), any())).thenReturn(Mono.empty());
    }

    @Test
    void finishAfterBothWrites() throws IOException {
        assertThat(this.finish(4)).isNull();
        verifyNoInteractions(this.storage, this.info);
        this.write(0, new byte[]{1, 2});
        assertThat(this.finish(5)).isNull();
        verifyNoInteractions(this.storage, this.info);
        assertThat(Files.readAllBytes(this.path)).containsExactly(1, 2, 3, 4);
        assertThat(this.finish(4)).isNotNull();
        final var order = inOrder(this.storage, this.info);
        order.verify(this.storage).upload(eq(this.path), startsWith("alarm/"), eq(NAME));
        order.verify(this.info).saveAlarmInfo(eq("123"), startsWith("alarm/"), any());
        assertThat(this.path).doesNotExist();
    }

    @Test
    void failedFragmentPreventsCompletion() throws IOException {
        this.write(0, new byte[]{1, 2});
        assertThatThrownBy(() -> this.write(4, new byte[]{5})).hasRootCauseInstanceOf(IOException.class);
        assertThat(this.finish(4)).isNull();
        verifyNoInteractions(this.storage, this.info);
        assertThat(this.path).exists();
    }

    @Test
    void uploadFailureSkipsMetadata() throws IOException {
        this.write(0, new byte[]{1, 2});
        doReturn(Mono.error(new IllegalStateException())).when(this.storage).upload(any(), any(), any());
        assertThat(this.finish(4)).isNull();
        verifyNoInteractions(this.info);
        assertThat(this.path).exists();
    }

    @Test
    void metadataFailureKeepsFile() throws IOException {
        this.write(0, new byte[]{1, 2});
        doReturn(Mono.error(new IllegalStateException())).when(this.info).saveAlarmInfo(any(), any(), any());
        assertThat(this.finish(4)).isNull();
        verify(this.storage).upload(eq(this.path), any(), any());
        assertThat(this.path).exists();
    }

    @Test
    void cleanupFailureStillAcknowledges() throws IOException {
        this.write(0, new byte[]{1, 2});
        doAnswer(invocation -> {
            // 用非空目录模拟临时文件无法删除
            Files.delete(this.path);
            Files.createDirectory(this.path);
            Files.createFile(this.path.resolve("keep"));
            return Mono.empty();
        }).when(this.info).saveAlarmInfo(any(), any(), any());
        final var reply = this.finish(4);
        assertThat(reply).isNotNull();
        assertThat(reply.getUploadResult()).isZero();
        assertThat(this.path).exists();
    }

    private void write(long offset, byte[] data) throws IOException {
        this.files.write("123", new BuiltinMessage30316364().setFileName(NAME)
                .setDataOffset(offset).setDataLength(data.length).setData(data)).block();
    }

    private @Nullable BuiltinMessage9212 finish(long size) {
        final var body = new BuiltinMessage1212().setFileName(NAME).setFileSize(size);
        return new AttachmentFileHandler(this.files).finish(new Jt808RequestEntity<>(this.request, body)).block();
    }
}
