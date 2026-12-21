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

package io.github.hylexus.xtream.quickstart.ext.jt808.attachment.nonblocking.service;

import com.github.benmanes.caffeine.cache.Ticker;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage1210;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage1211;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage1212;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage30316364;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage9212;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.response.ServerCommonReplyMessage;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestEntity;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestHeader;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ServerType;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Session;
import io.github.hylexus.xtream.quickstart.ext.jt808.attachment.nonblocking.handler.AttachmentFileHandlerNonBlocking;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AttachmentFileHandlerTest {
    private static final String TERMINAL = "013912344329";
    private static final String FILE = "alarm.png";
    private final Jt808Request request = mock(Jt808Request.class);
    private final Jt808Session session = mock(Jt808Session.class);

    AttachmentFileHandlerTest() {
        final Jt808RequestHeader header = mock(Jt808RequestHeader.class);
        when(header.terminalId()).thenReturn(TERMINAL);
        when(this.request.header()).thenReturn(header);
        when(this.request.serverType()).thenReturn(Jt808ServerType.ATTACHMENT_SERVER);
        when(this.session.terminalId()).thenReturn(TERMINAL);
    }

    @Test
    void expiresIdleAttachmentsIndependently(@TempDir Path directory) {
        final var elapsed = new AtomicLong();
        final var handler = new AttachmentFileHandlerNonBlocking(
                new AttachmentFileServiceNonblocking(directory, elapsed::get, Schedulers.boundedElastic()));
        this.register(handler, "active.png", "idle.png");
        assertEquals((short) 0, this.start(handler, "active.png", 4).getResult());
        elapsed.set(Duration.ofMinutes(4).toNanos());
        this.write(handler, "active.png", 0, new byte[]{1});
        this.register(handler, "new.png");

        elapsed.set(Duration.ofMinutes(6).toNanos());
        assertEquals((short) 2, this.start(handler, "idle.png", 4).getResult());
        assertEquals((short) 0, this.start(handler, "active.png", 4).getResult());
        assertEquals((short) 0, this.start(handler, "new.png", 4).getResult());
    }

    @Test
    void completesLocalFileAndClearsOnlyItsRegistration(@TempDir Path directory) throws IOException {
        final var handler = new AttachmentFileHandlerNonBlocking(new AttachmentFileServiceNonblocking(directory));
        this.register(handler, FILE, "other.png");
        assertEquals((short) 0, this.start(handler, FILE, 4).getResult());
        this.write(handler, FILE, 2, new byte[]{3, 4});

        // 只收到 [2, 4)：不生成成品，要求终端补传 [0, 2)
        assertRetransmit(this.finish(handler, FILE, 4), 0, 2);
        assertTrue(onlyFile(directory).getFileName().toString().endsWith(".part"));

        this.write(handler, FILE, 0, new byte[]{1, 2});
        assertNull(this.finish(handler, FILE, 5));
        final var reply = Objects.requireNonNull(this.finish(handler, FILE, 4));
        assertEquals((short) 0, reply.getUploadResult());
        assertEquals(FILE, reply.getFileName());

        final Path file = onlyFile(directory);
        assertFalse(file.getFileName().toString().endsWith(".part"));
        assertArrayEquals(new byte[]{1, 2, 3, 4}, Files.readAllBytes(file));
        // 终端没收到 0x9212 而重发 0x1212：直接确认，成品不变
        assertEquals((short) 0, Objects.requireNonNull(this.finish(handler, FILE, 4)).getUploadResult());
        assertEquals(file, onlyFile(directory));
        assertEquals((short) 0, this.start(handler, "other.png", 4).getResult());
    }

    @Test
    void rejectsMismatchedStartSize(@TempDir Path directory) throws IOException {
        final var handler = new AttachmentFileHandlerNonBlocking(new AttachmentFileServiceNonblocking(directory));
        this.register(handler, FILE);
        assertEquals((short) 2, this.start(handler, FILE, 5).getResult());
        try (final var files = Files.list(directory)) {
            assertEquals(0L, files.count());
        }
        assertEquals((short) 0, this.start(handler, FILE, 4).getResult());
    }

    @Test
    void writeFailurePreventsCompletionEvenWithFullCoverage(@TempDir Path directory) throws IOException {
        final var handler = new AttachmentFileHandlerNonBlocking(new AttachmentFileServiceNonblocking(directory));
        this.register(handler, FILE);
        assertEquals((short) 0, this.start(handler, FILE, 4).getResult());
        this.write(handler, FILE, 0, new byte[]{1, 2, 3, 4});
        final var error = assertThrows(RuntimeException.class, () -> this.write(handler, FILE, 4, new byte[]{5}));
        assertInstanceOf(IOException.class, error.getCause());
        assertNull(this.finish(handler, FILE, 4));
        assertTrue(onlyFile(directory).getFileName().toString().endsWith(".part"));
    }

    @Test
    void waitsForQueuedWriteBeforeAcknowledgingCompletion(@TempDir Path directory) throws Exception {
        final var scheduler = Schedulers.newSingle("attachment-disk-test");
        final var releaseDisk = new CountDownLatch(1);
        try {
            final var handler = new AttachmentFileHandlerNonBlocking(new AttachmentFileServiceNonblocking(directory, Ticker.systemTicker(), scheduler));
            this.register(handler, FILE);
            assertEquals((short) 0, this.start(handler, FILE, 4).getResult());

            final var diskPaused = new CountDownLatch(1);
            scheduler.schedule(() -> {
                diskPaused.countDown();
                try {
                    releaseDisk.await();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue(diskPaused.await(5, TimeUnit.SECONDS));
            final var writing = handler.processMsg30316364(this.request, fragment(FILE, 0, new byte[]{1, 2, 3, 4}), this.session).toFuture();
            final var finishing = handler.processMsg0x1212(this.completion(FILE, 4), this.session).toFuture();
            assertFalse(writing.isDone());
            assertFalse(finishing.isDone());

            releaseDisk.countDown();
            writing.get(5, TimeUnit.SECONDS);
            final var reply = Objects.requireNonNull(finishing.get(5, TimeUnit.SECONDS));
            assertEquals((short) 0, reply.getUploadResult());
            assertArrayEquals(new byte[]{1, 2, 3, 4}, Files.readAllBytes(onlyFile(directory)));
        } finally {
            releaseDisk.countDown();
            scheduler.dispose();
        }
    }

    private void register(AttachmentFileHandlerNonBlocking handler, String... names) {
        final var items = Arrays.stream(names)
                .map(name -> new BuiltinMessage1210.AttachmentItem().setFileName(name).setFileSize(4))
                .toList();
        final var group = new BuiltinMessage1210().setAttachmentItemList(items);
        handler.processMsg0x1210(new Jt808RequestEntity<>(this.request, group), this.session).block(Duration.ofSeconds(5));
    }

    private void register(AttachmentFileHandlerNonBlocking handler, BuiltinMessage1210 group) {
        handler.processMsg0x1210(new Jt808RequestEntity<>(this.request, group), this.session).block(Duration.ofSeconds(5));
    }

    private ServerCommonReplyMessage start(AttachmentFileHandlerNonBlocking handler, String name, long size) {
        final var body = new BuiltinMessage1211().setFileName(name).setFileSize(size);
        return Objects.requireNonNull(handler.processMsg0x1211(new Jt808RequestEntity<>(this.request, body), this.session)
                .block(Duration.ofSeconds(5)));
    }

    private void write(AttachmentFileHandlerNonBlocking handler, String name, long offset, byte[] data) {
        handler.processMsg30316364(this.request, fragment(name, offset, data), this.session).block(Duration.ofSeconds(5));
    }

    private static BuiltinMessage30316364 fragment(String name, long offset, byte[] data) {
        return new BuiltinMessage30316364().setFileName(name).setDataOffset(offset)
                .setDataLength(data.length).setData(data);
    }

    private @Nullable BuiltinMessage9212 finish(AttachmentFileHandlerNonBlocking handler, String name, long size) {
        return handler.processMsg0x1212(this.completion(name, size), this.session)
                .block(Duration.ofSeconds(5));
    }

    private Jt808RequestEntity<BuiltinMessage1212> completion(String name, long size) {
        return new Jt808RequestEntity<>(this.request, new BuiltinMessage1212().setFileName(name).setFileSize(size));
    }

    private static Path onlyFile(Path directory) throws IOException {
        try (final var paths = Files.list(directory)) {
            final var files = paths.toList();
            assertEquals(1, files.size());
            return files.getFirst();
        }
    }

    @Test
    void requestsRetransmissionForEveryGap(@TempDir Path directory) throws IOException {
        final var handler = new AttachmentFileHandlerNonBlocking(new AttachmentFileServiceNonblocking(directory));
        this.register(handler, FILE);
        this.start(handler, FILE, 4);
        this.write(handler, FILE, 1, new byte[]{2});
        // 已收到 [1, 2)，缺 [0, 1) 和 [2, 4)
        assertRetransmit(this.finish(handler, FILE, 4), 0, 1, 2, 2);

        // 补传后再次发送 0x1212 才生成成品
        this.write(handler, FILE, 0, new byte[]{1});
        this.write(handler, FILE, 2, new byte[]{3, 4});
        final var reply = Objects.requireNonNull(this.finish(handler, FILE, 4));
        assertEquals((short) 0, reply.getUploadResult());
        assertArrayEquals(new byte[]{1, 2, 3, 4}, Files.readAllBytes(onlyFile(directory)));
    }

    @Test
    void repeatedStartRestartsUpload(@TempDir Path directory) throws IOException {
        final var handler = new AttachmentFileHandlerNonBlocking(new AttachmentFileServiceNonblocking(directory));
        this.register(handler, FILE);
        this.start(handler, FILE, 4);
        this.write(handler, FILE, 0, new byte[]{1, 2, 3, 4});

        // 终端重发 0x1211：临时文件被截断，之前写入的分片不再计入
        assertEquals((short) 0, this.start(handler, FILE, 4).getResult());
        assertEquals(0L, Files.size(onlyFile(directory)));
        assertRetransmit(this.finish(handler, FILE, 4), 0, 4);

        this.write(handler, FILE, 0, new byte[]{5, 6, 7, 8});
        assertEquals((short) 0, Objects.requireNonNull(this.finish(handler, FILE, 4)).getUploadResult());
        assertArrayEquals(new byte[]{5, 6, 7, 8}, Files.readAllBytes(onlyFile(directory)));
    }

    @Test
    void retransmitRequestIsLimitedTo255Items(@TempDir Path directory) throws IOException {
        final var handler = new AttachmentFileHandlerNonBlocking(new AttachmentFileServiceNonblocking(directory));
        final var item = new BuiltinMessage1210.AttachmentItem().setFileName(FILE).setFileSize(1000);
        this.register(handler, new BuiltinMessage1210().setAttachmentItemList(List.of(item)));
        this.start(handler, FILE, 1000);
        // 每隔一个字节写入一片，共 500 个空洞
        for (int offset = 0; offset < 1000; offset += 2) {
            this.write(handler, FILE, offset, new byte[]{1});
        }
        final var reply = this.finish(handler, FILE, 1000);
        assertNotNull(reply);
        assertEquals((short) 1, reply.getUploadResult());
        assertEquals((short) 255, reply.getPackageCountToReTransmit());
        assertEquals(255, reply.getRetransmitItemList().size());
        assertEquals(1L, reply.getRetransmitItemList().getFirst().getDataOffset());
    }

    @Test
    void deletesPartialFileOfExpiredOrReplacedRegistration(@TempDir Path directory) throws Exception {
        final var elapsed = new AtomicLong();
        final var handler = new AttachmentFileHandlerNonBlocking(new AttachmentFileServiceNonblocking(directory, elapsed::get, Schedulers.boundedElastic()));
        this.register(handler, FILE);
        this.start(handler, FILE, 4);
        assertEquals(1L, fileCount(directory));

        // 登记五分钟没有访问：下一次访问时过期，临时文件随之删除
        elapsed.set(Duration.ofMinutes(6).toNanos());
        assertEquals((short) 2, this.start(handler, FILE, 4).getResult());
        waitUntil(() -> fileCount(directory) == 0);

        // 同名文件重新登记：旧登记的临时文件被删除
        this.register(handler, FILE);
        this.start(handler, FILE, 4);
        assertEquals(1L, fileCount(directory));
        this.register(handler, FILE);
        waitUntil(() -> fileCount(directory) == 0);
    }

    private static void assertRetransmit(@Nullable BuiltinMessage9212 reply, long... offsetAndLength) {
        assertNotNull(reply);
        assertEquals((short) 1, reply.getUploadResult());
        assertEquals((short) (offsetAndLength.length / 2), reply.getPackageCountToReTransmit());
        final var actual = reply.getRetransmitItemList().stream()
                .flatMap(item -> Stream.of(item.getDataOffset(), item.getDataLength()))
                .toList();
        assertEquals(LongStream.of(offsetAndLength).boxed().toList(), actual);
    }

    private static long fileCount(Path directory) {
        try (final var paths = Files.list(directory)) {
            return paths.count();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        final long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "条件在 5 秒内未满足");
            Thread.sleep(20);
        }
    }
}
