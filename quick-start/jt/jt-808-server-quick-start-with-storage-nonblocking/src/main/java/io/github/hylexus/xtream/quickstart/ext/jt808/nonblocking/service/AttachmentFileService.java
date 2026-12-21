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

package io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.RemovalCause;
import com.github.benmanes.caffeine.cache.Scheduler;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage1210;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage1211;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage1212;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage30316364;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 将一次报警中的每个附件独立组装成文件，再将文件存入 RustFS、将报警信息和对象键写入 MySQL。
 * <p>
 * 从 {@link #register} 登记的文件清单中选一个文件，沿着 {@link #start}（创建临时文件）、
 * {@link #write}（按偏移写入分片）和 {@link #finish}（校验并保存）跟踪一次上传。
 * 终端发出 0x1212 只表示发送结束。{@link #finish} 发出空列表表示文件已保存，处理器才回复 0x9212 上传成功；
 * 发出缺失区间表示还有分片没收到，处理器回复 0x9212 要求终端补传。保存失败时发出错误信号，处理器不回复。
 *
 * @author Codex (AI)
 */
@Service
public class AttachmentFileService {
    private static final Logger log = LoggerFactory.getLogger(AttachmentFileService.class);
    // 上传进度只保存在内存中，最后一次访问 5 分钟后过期。
    // 过期或被同名文件的重新登记替换时，同步删除磁盘上的临时文件；保存成功后的清理由 cleanup 完成。
    // 保存失败不会移除进度，终端在过期前重发 0x1212 即可重试。
    private final Cache<Key, Upload> uploads = Caffeine.newBuilder()
            .expireAfterAccess(Duration.ofMinutes(5))
            // 没有缓存读写时也按时触发过期，否则无人访问的残留文件要等到下一次缓存操作才会被清理。
            .scheduler(Scheduler.systemScheduler())
            .removalListener((Key key, Upload upload, RemovalCause cause) -> {
                if (upload != null && cause != RemovalCause.EXPLICIT) {
                    deleteTemporaryFile(upload.path);
                }
            })
            .build();
    // 已保存成功的附件。终端没收到 0x9212 而重发 0x1212 时，直接确认，不再重复上传和入库。
    private final Cache<Key, Boolean> completed = Caffeine.newBuilder().expireAfterWrite(Duration.ofMinutes(5)).build();
    private final Path directory;
    private final ObjectStorageService storage;
    private final AttachmentInfoService info;

    public AttachmentFileService(
            @Value("${demo.attachment.temporary-directory}") Path directory,
            ObjectStorageService storage, AttachmentInfoService info) {
        this.directory = directory;
        this.storage = storage;
        this.info = info;
    }

    /**
     * 还没有收到的数据区间，终端需要补传。
     *
     * @param offset 区间起始偏移
     * @param length 区间长度
     */
    public record Gap(long offset, long length) {
    }

    // 0x1210 一次登记多个文件，后续报文用终端号和文件名找到各自的上传进度。
    private record Key(String terminal, String name) {
        Key {
            name = name.trim();
        }
    }

    public void register(String terminal, BuiltinMessage1210 group) {
        for (final BuiltinMessage1210.AttachmentItem item : group.getAttachmentItemList()) {
            // 报警编号、时间等信息由清单中的文件共享，保存单个附件时通过 group 取回。
            item.setGroup(group);
            final Key key = new Key(terminal, item.getFileName());
            // 重新登记表示一次新的上传，旧的完成记录不能再用来确认 0x1212。
            this.completed.invalidate(key);
            this.uploads.put(key, new Upload(item, this.directory));
        }
    }

    private Upload lookup(Key key) {
        final Upload upload = this.uploads.getIfPresent(key);
        if (upload == null) {
            throw new IllegalStateException("缺少附件登记信息 " + key);
        }
        return upload;
    }

    public Mono<Void> start(String terminal, BuiltinMessage1211 body) {
        // 创建目录和文件会阻塞当前线程，交给 boundedElastic 执行，完成后处理器再应答 0x1211。
        return Mono.fromCallable(() -> {
            this.lookup(new Key(terminal, body.getFileName())).start(body);
            return true;
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    public Mono<Void> write(String terminal, BuiltinMessage30316364 body) {
        final Key key = new Key(terminal, body.getFileName());
        return Mono.defer(() -> this.lookup(key).enqueue(body))
                .doOnError(ex -> log.error("附件分片写入失败 {}", key, ex));
    }

    /**
     * @return 空列表表示附件已保存；否则是需要终端补传的区间，此时没有保存任何内容，终端补传后可以再次发送 0x1212
     */
    public Mono<List<Gap>> finish(String terminal, BuiltinMessage1212 body) {
        final Key key = new Key(terminal, body.getFileName());
        return Mono.defer(() -> {
            if (this.uploads.getIfPresent(key) == null && this.completed.getIfPresent(key) != null) {
                return Mono.just(List.<Gap>of());
            }
            final Upload upload = this.lookup(key);
            // 同一个附件同一时间只处理一个 0x1212，避免重复上传和重复入库。重复到达的请求失败后，终端稍后重发即可。
            if (!upload.finishing.compareAndSet(false, true)) {
                return Mono.error(new IllegalStateException("附件正在保存 " + key));
            }
            // 0x1212 到达时，最后一片可能仍在写盘。then 会等已入队的分片全部写入成功后再校验。
            // UDP 的分片可能晚于 0x1212 到达，缺片不算失败，交给终端补传。
            // 校验通过后先上传文件，再保存元数据。若 MySQL 写入失败，RustFS 中的对象和临时文件都会保留，
            // 重试时会用同一个对象键覆盖上传。
            return upload.pending()
                    .then(Mono.fromCallable(() -> upload.missing(body.getFileSize())))
                    .flatMap(gaps -> {
                        if (!gaps.isEmpty()) {
                            // 缺片时没有保存任何内容，终端补传后可以再次发送 0x1212。
                            upload.finishing.set(false);
                            return Mono.just(gaps);
                        }
                        return this.storage.upload(upload.path, upload.objectKey, key.name())
                                .then(Mono.defer(() -> this.info.saveAlarmInfo(terminal, upload.objectKey, upload.item)))
                                .then(Mono.fromRunnable(() -> {
                                    this.completed.put(key, Boolean.TRUE);
                                    this.cleanup(key, upload);
                                }).subscribeOn(Schedulers.boundedElastic()))
                                .thenReturn(gaps);
                    })
                    .doOnError(ex -> {
                        log.error("附件未完成，对象键={}", upload.objectKey, ex);
                        // 保留上传进度和临时文件，终端重发 0x1212 时可以重试。
                        upload.finishing.set(false);
                    })
                    .doOnCancel(() -> upload.finishing.set(false));
        });
    }

    private void cleanup(Key key, Upload upload) {
        // 同一终端可能已重新登记同名文件，只移除本次上传对应的进度。
        this.uploads.asMap().remove(key, upload);
        // 文件和元数据都已保存，删除临时文件失败只记日志，仍可向终端确认成功。
        deleteTemporaryFile(upload.path);
    }

    private static void deleteTemporaryFile(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ex) {
            log.warn("清理临时文件失败 {}", path, ex);
        }
    }

    private static final class Upload {
        private final BuiltinMessage1210.AttachmentItem item;
        private final Path path;
        private final String objectKey;
        // 以分片起始偏移为键、结束偏移（不含）为值。TreeMap 让校验按文件偏移遍历，即使分片乱序到达。
        private final TreeMap<Long, Long> fragments = new TreeMap<>();
        private boolean failed;
        // 每个文件有自己的 tail。初始状态没有待写分片，第一片可以直接开始。
        private Mono<Void> tail = Mono.empty();
        private final AtomicBoolean finishing = new AtomicBoolean();

        private Upload(BuiltinMessage1210.AttachmentItem item, Path directory) {
            this.item = item;
            // 用同一个 UUID 关联临时文件和对象键，避免把终端传来的文件名拼进本地路径。
            final String id = UUID.randomUUID().toString();
            this.path = directory.resolve(id);
            this.objectKey = "alarm/" + id;
        }

        synchronized void start(BuiltinMessage1211 body) throws IOException {
            // 0x1211 声明的大小必须与 0x1210 清单一致，后续分片的写入范围以清单为准。
            if (body.getFileSize() <= 0 || body.getFileSize() != this.item.getFileSize()) {
                throw new IllegalArgumentException("附件声明大小不一致");
            }
            this.item.setFileType(body.getFileType());
            Files.createDirectories(this.path.getParent());
            // 终端重发 0x1211 视为从头上传：创建或截断临时文件，并丢弃之前记录的分片、失败状态和写入链。
            Files.write(this.path, new byte[0]);
            this.fragments.clear();
            this.failed = false;
            this.tail = Mono.empty();
        }

        // 在锁内把新分片接到 tail 之后。同一文件按入队顺序写入，不同文件可以并行写入。
        // toFuture() 立即订阅这条链。上一片写入成功后，才在 boundedElastic 上执行本次阻塞写入。
        synchronized Mono<Void> enqueue(BuiltinMessage30316364 body) {
            final CompletableFuture<Void> completion = this.tail.then(Mono.fromCallable(() -> {
                this.write(body);
                return true;
            }).subscribeOn(Schedulers.boundedElastic())).then().toFuture();
            // 后续分片和 finish 共享这次写入的结果。true 表示某个等待者取消订阅时，写入仍会继续。
            this.tail = Mono.fromFuture(completion, true);
            return this.tail;
        }

        synchronized Mono<Void> pending() {
            // 返回当前写入链的完成信号。此后才入队的分片不会追加到这个 Mono 中。
            return this.tail;
        }

        void write(BuiltinMessage30316364 body) throws IOException {
            final long offset = body.getDataOffset();
            final long length = body.getDataLength();
            try (final FileChannel file = FileChannel.open(this.path, StandardOpenOption.WRITE)) {
                if (offset < 0 || length <= 0 || length != body.getData().length || offset > this.item.getFileSize() - length) {
                    throw new IOException("分片超出附件范围");
                }
                // 按 0x30316364 携带的偏移定位，允许末片先到。一次 write 可能只写入部分数据。
                file.position(offset);
                final ByteBuffer data = ByteBuffer.wrap(body.getData());
                while (data.hasRemaining()) {
                    final int ignored = file.write(data);
                }
                // 整片写完才记录范围。同一起点收到多次时，保留最远的结束偏移。
                this.fragments.merge(offset, offset + length, Math::max);
            } catch (IOException ex) {
                this.failed = true;
                throw ex;
            }
        }

        List<Gap> missing(long size) {
            // 同时核对 0x1212 和 0x1210 声明的大小。写入出错或大小不符无法靠补传解决，直接失败。
            if (this.failed || size <= 0 || size != this.item.getFileSize()) {
                throw new IllegalStateException("附件写入失败或声明大小不一致");
            }
            // 末片先到也能把文件撑到声明长度，因此要检查已写入的区间能否连续覆盖 [0, size)。
            // 例如 [0, 4) 和 [6, 10) 之间缺少 [4, 6)，而 [0, 6) 和 [4, 10) 虽有重叠却覆盖完整。
            final List<Gap> gaps = new ArrayList<>();
            long end = 0;
            for (final var part : this.fragments.entrySet()) {
                // [0, end) 是目前连续覆盖的范围。分片起点晚于 end，说明 [end, 起点) 还没收到。
                if (part.getKey() > end) {
                    gaps.add(new Gap(end, part.getKey() - end));
                }
                end = Math.max(end, part.getValue());
            }
            if (end < size) {
                gaps.add(new Gap(end, size - end));
            }
            return gaps;
        }
    }
}
