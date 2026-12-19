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

package io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.pubsub;

import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEventPublisher;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEventSubscriberInfo;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.domain.event.Jt808EventPayloads;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.domain.values.Jt808EventType;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.service.TraceLogService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.core.Disposables;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;

/**
 * 应用启动时订阅收发事件，交给 {@link TraceLogService} 分别写入请求表和响应表。
 * JDBC 调用会阻塞当前线程，通过 subscribeOn 将每次写入交给虚拟线程。
 *
 * @author hylexus
 * @author Codex (AI)
 */
@Component
@RequiredArgsConstructor
public class Jt808TraceLogSubscriber implements CommandLineRunner, AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(Jt808TraceLogSubscriber.class);

    private final XtreamEventPublisher eventPublisher;
    private final TraceLogService traceLogService;
    private final Scheduler writer = Schedulers.fromExecutorService(Executors.newVirtualThreadPerTaskExecutor());
    private final Disposable.Swap subscription = Disposables.swap();

    @Override
    public void run(String... args) {
        final XtreamEventSubscriberInfo info = XtreamEventSubscriberInfo.of(
                Set.of(Jt808EventType.RECEIVE_PACKAGE, Jt808EventType.SEND_PACKAGE),
                Map.of("source", "jt-808-server-quick-start-with-storage", "desc", "订阅报文并写入数据库")
        );
        // 在 flatMap 内处理单条事件的异常，避免一次写库失败终止整个订阅。
        this.subscription.update(
                this.eventPublisher.subscribe(info)
                        .flatMap(event -> Mono
                                .fromRunnable(() -> {
                                    switch (event.payload()) {
                                        case Jt808EventPayloads.Jt808ReceiveEvent request -> this.traceLogService.afterRequestDecode(request);
                                        case Jt808EventPayloads.Jt808SendEvent response -> this.traceLogService.beforeResponseSend(response);
                                        default -> {
                                        }
                                    }
                                })
                                .subscribeOn(this.writer)
                                .onErrorResume(error -> {
                                    if (event.payload() instanceof Jt808EventPayloads.TraceEvent trace) {
                                        log.error("报文写入失败，事件类型={}，requestId={}", trace.getClass().getSimpleName(), trace.requestId(), error);
                                    }
                                    return Mono.empty();
                                })
                        )
                        .subscribe()
        );
    }

    @Override
    public void close() {
        this.subscription.dispose();
        this.writer.dispose();
    }
}
