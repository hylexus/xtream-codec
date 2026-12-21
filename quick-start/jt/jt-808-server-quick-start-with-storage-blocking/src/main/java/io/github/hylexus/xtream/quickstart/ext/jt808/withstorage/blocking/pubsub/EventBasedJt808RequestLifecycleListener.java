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

import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808RequestLifecycleListener;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEventPublisher;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.domain.event.Jt808EventPayloads;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.domain.values.Jt808EventType;
import io.netty.buffer.ByteBuf;
import org.springframework.stereotype.Component;
import reactor.netty.NettyInbound;

import java.time.LocalDateTime;

/**
 * 在请求解码后和应答发送前分别发布事件，由 {@link Jt808TraceLogSubscriber} 异步写入 MySQL。
 * 终端收到应答时，页面上的报文记录可能还没写完。
 *
 * @author hylexus
 * @author Codex (AI)
 */
@Component
public class EventBasedJt808RequestLifecycleListener implements Jt808RequestLifecycleListener {
    // 苏标附件码流（0x30316364）每片都携带附件内容，不作为报文日志写入 MySQL。
    // 否则 text 列（65535 字节）会放不下较大的分片，附件内容也会在库里再以 HEX 存一份。
    private static final int MESSAGE_ID_ATTACHMENT_STREAM = 0x30316364;
    private final XtreamEventPublisher eventPublisher;

    public EventBasedJt808RequestLifecycleListener(XtreamEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Override
    public void afterRequestDecoded(NettyInbound nettyInbound, ByteBuf rawPayload, Jt808Request request) {
        if (request.messageId() == MESSAGE_ID_ATTACHMENT_STREAM) {
            return;
        }
        final LocalDateTime receiveTime = LocalDateTime.now();
        // publishIfNecessary 仅在有订阅者关注该事件时，才会在当前线程同步调用 Supplier.get()。
        // fromRequest 在事件发布前将 ByteBuf 中的报文转为 HEX，异步订阅者无需再读取可能已释放的缓冲区。
        this.eventPublisher.publishIfNecessary(
                Jt808EventType.RECEIVE_PACKAGE,
                () -> Jt808EventPayloads.Jt808ReceiveEvent.fromRequest(rawPayload, request, receiveTime)
        );
    }

    @Override
    public void beforeResponseSend(Jt808Request request, ByteBuf response) {
        final LocalDateTime sentAt = LocalDateTime.now();
        this.eventPublisher.publishIfNecessary(
                Jt808EventType.SEND_PACKAGE,
                () -> Jt808EventPayloads.Jt808SendEvent.of(request, response, sentAt)
        );
    }
}
