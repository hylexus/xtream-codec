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

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage1210;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage1211;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage1212;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage30316364;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

/**
 * 在本地组装苏标报警附件。
 * <p>
 * 从 {@link #register} 登记文件清单，经 {@link #start} 创建临时文件和 {@link #write} 写入分片，
 * 到 {@link #finish} 校验后保留成品。处理器只在完成方法成功时回复 0x9212 成功。
 *
 * @author hylexus
 * @author Codex (AI)
 */
@Service
public class AttachmentFileServiceNonblocking {
    private static final Logger log = LoggerFactory.getLogger(AttachmentFileServiceNonblocking.class);
    private final Path directory;
    private final Cache<Key, Upload> uploads;
    private final Scheduler fileScheduler;

    @Autowired
    public AttachmentFileServiceNonblocking(@Value("${demo-app.attachment-server.temporary-path}") Path directory) {
        this(directory, Ticker.systemTicker(), Schedulers.boundedElastic());
    }

    AttachmentFileServiceNonblocking(Path directory, Ticker ticker, Scheduler fileScheduler) {
        this.directory = directory;
        this.fileScheduler = fileScheduler;
        // 只缓存上传状态。某个文件连续五分钟未访问时，磁盘上的 .part 文件仍可供排查。
        this.uploads = Caffeine.newBuilder().expireAfterAccess(Duration.ofMinutes(5)).ticker(ticker).build();
    }

    // 0x1210 可以一次登记多个文件，后续报文按终端号和文件名查找。
    private record Key(String terminal, String name) {
        Key {
            name = name.trim();
        }
    }

    public void register(String terminal, BuiltinMessage1210 group) {
        for (final var item : group.getAttachmentItemList()) {
            this.uploads.put(new Key(terminal, item.getFileName()), new Upload(item.getFileSize(), this.directory, this.fileScheduler));
        }
    }

    private Upload lookup(Key key) {
        final Upload upload = this.uploads.getIfPresent(key);
        if (upload == null) {
            throw new IllegalArgumentException("缺少附件登记信息 " + key);
        }
        return upload;
    }

    public Mono<Void> start(String terminal, BuiltinMessage1211 body) {
        final Key key = new Key(terminal, body.getFileName());
        return Mono.defer(() -> {
            final Upload upload = this.lookup(key);
            return upload.enqueue(() -> {
                upload.start(body.getFileSize());
                return null;
            });
        });
    }

    public Mono<Void> write(String terminal, BuiltinMessage30316364 body) {
        final Key key = new Key(terminal, body.getFileName());
        return Mono.defer(() -> {
            final Upload upload = this.lookup(key);
            return upload.enqueue(() -> {
                upload.write(body);
                return null;
            });
        }).doOnError(ex -> log.error("附件分片写入失败 {}", key, ex));
    }

    public Mono<Void> finish(String terminal, BuiltinMessage1212 body) {
        final Key key = new Key(terminal, body.getFileName());
        return Mono.defer(() -> {
            final Upload upload = this.lookup(key);
            // 完成处理排在已提交的磁盘操作之后，也在文件调度器上执行。
            return upload.enqueue(() -> {
                final Path file = upload.finish(body.getFileSize());
                this.uploads.asMap().remove(key, upload);
                log.info("附件已保存 {}，本地文件={}", key, file);
                return null;
            });
        });
    }

    private static final class Upload {
        private final long fileSize;
        private final Path partialPath;
        private final Path completedPath;
        // 键是起始偏移，值是结束偏移（不含）。按起点排序后可检查文件覆盖范围。
        private final TreeMap<Long, Long> fragments = new TreeMap<>();
        private boolean started;
        private boolean failed;
        private final Scheduler fileScheduler;
        private Mono<Void> tail = Mono.empty();

        private Upload(long fileSize, Path directory, Scheduler fileScheduler) {
            this.fileSize = fileSize;
            this.fileScheduler = fileScheduler;
            // 用服务端生成的文件名区分不同上传。终端传入的文件名只参与查找和日志。
            final String id = UUID.randomUUID().toString();
            this.partialPath = directory.resolve(id + ".part");
            this.completedPath = directory.resolve(id);
        }

        // 在锁内将操作接到当前队尾，磁盘读写交给 fileScheduler。toFuture() 立即订阅这次操作。
        synchronized Mono<Void> enqueue(Callable<Void> operation) {
            final CompletableFuture<Void> task = this.tail.then(Mono.fromCallable(operation).subscribeOn(this.fileScheduler))
                    .then().toFuture();
            final Mono<Void> result = Mono.fromFuture(task, true);
            // 单个调用者仍收到错误。队尾只等待操作结束，让缺片校验失败后仍可写入后到的分片。
            this.tail = result.onErrorComplete();
            return result;
        }

        void start(long size) throws IOException {
            if (size <= 0 || size != this.fileSize) {
                throw new IllegalArgumentException("附件开始报文的大小与登记不一致");
            }
            if (!this.started) {
                Files.createDirectories(this.partialPath.getParent());
                Files.createFile(this.partialPath);
                this.started = true;
            }
        }

        void write(BuiltinMessage30316364 body) throws IOException {
            final long offset = body.getDataOffset();
            final long length = body.getDataLength();
            try (final FileChannel file = FileChannel.open(this.partialPath, StandardOpenOption.WRITE)) {
                if (offset < 0 || length <= 0 || length != body.getData().length || offset > this.fileSize - length) {
                    throw new IOException("分片超出附件范围");
                }
                // 终端可乱序发送分片。整片写完后才更新覆盖区间。
                file.position(offset);
                final ByteBuffer data = ByteBuffer.wrap(body.getData());
                while (data.hasRemaining()) {
                    final int ignored = file.write(data);
                }
                this.fragments.merge(offset, offset + length, Math::max);
            } catch (IOException ex) {
                this.failed = true;
                throw ex;
            }
        }

        Path finish(long size) throws IOException {
            // 末片先到也可能让文件达到目标长度。end 表示从 0 开始连续写到的位置。
            // 例如 [0, 4) 和 [6, 10) 中间仍缺少 [4, 6)。
            long end = 0;
            for (final var part : this.fragments.entrySet()) {
                if (part.getKey() > end) {
                    break;
                }
                end = Math.max(end, part.getValue());
            }
            if (this.failed || size <= 0 || size != this.fileSize || end != size) {
                throw new IllegalStateException("附件写入失败或数据不完整");
            }
            // 完整的文件去掉 .part 后缀，留在本地供查看。
            return Files.move(this.partialPath, this.completedPath);
        }
    }
}
