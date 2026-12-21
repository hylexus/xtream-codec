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

package io.github.hylexus.xtream.quickstart.ext.jt808.attachment.nonblocking.handler;

import io.github.hylexus.xtream.codec.base.annotation.ReferencedByDocs;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.*;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.response.ServerCommonReplyMessage;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808RequestBody;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808RequestHandler;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808RequestHandlerMapping;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808ResponseBody;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestEntity;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ServerType;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Session;
import io.github.hylexus.xtream.quickstart.ext.jt808.attachment.nonblocking.service.AttachmentFileServiceNonblocking;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 苏标附件服务处理器
 * <p>
 * 校验通过并保留本地文件后，才对 0x1212 回复 0x9212 成功。分片没收齐时回复 0x9212 要求终端补传缺失的区间，
 * 终端补传后再发 0x1212。校验失败时不回复，终端超时后可以重发 0x1212。
 *
 * @author hylexus
 */
@Component
@Jt808RequestHandler
@ReferencedByDocs("ext/jt/jt808/extension/jiangsu.md")
public class AttachmentFileHandlerNonBlocking {
    private static final Logger log = LoggerFactory.getLogger(AttachmentFileHandlerNonBlocking.class);
    // 0x9212 的补传数据包数量只有一个字节，一次最多要求补传 255 个区间。
    private static final int MAX_RETRANSMIT_ITEMS = 255;
    private final AttachmentFileServiceNonblocking files;

    public AttachmentFileHandlerNonBlocking(AttachmentFileServiceNonblocking files) {
        this.files = files;
    }

    @Jt808RequestHandlerMapping(messageIds = 0x1210)
    @Jt808ResponseBody(messageId = 0x8001)
    public Mono<ServerCommonReplyMessage> processMsg0x1210(Jt808RequestEntity<BuiltinMessage1210> request, Jt808Session session) {
        if (request.getServerType() != Jt808ServerType.ATTACHMENT_SERVER) {
            return Mono.just(ServerCommonReplyMessage.of(request, (byte) 3));
        }
        this.files.register(session.terminalId(), request.getBody());
        return Mono.just(ServerCommonReplyMessage.success(request));
    }

    @Jt808RequestHandlerMapping(messageIds = 0x1211)
    @Jt808ResponseBody(messageId = 0x8001)
    public Mono<ServerCommonReplyMessage> processMsg0x1211(Jt808RequestEntity<BuiltinMessage1211> request, Jt808Session session) {
        if (request.getServerType() != Jt808ServerType.ATTACHMENT_SERVER) {
            return Mono.just(ServerCommonReplyMessage.of(request, (byte) 3));
        }
        return this.files.start(session.terminalId(), request.getBody())
                .thenReturn(ServerCommonReplyMessage.success(request))
                .onErrorResume(ex -> {
                    log.error("[0x1211] 准备附件失败，终端={}，文件={}", session.terminalId(), request.getBody().getFileName(), ex);
                    final byte result = ex instanceof IllegalArgumentException ? (byte) 2 : (byte) 1;
                    return Mono.just(ServerCommonReplyMessage.of(request, result));
                });
    }

    @Jt808RequestHandlerMapping(messageIds = 0x30316364, desc = "苏标扩展码流")
    public Mono<Void> processMsg30316364(Jt808Request request, @Jt808RequestBody BuiltinMessage30316364 body, @Nullable Jt808Session session) {
        if (request.serverType() != Jt808ServerType.ATTACHMENT_SERVER || session == null) {
            log.warn("[0x30316364] 缺少附件会话，终端={}，文件={}", request.terminalId(), body.getFileName());
            return Mono.empty();
        }
        return this.files.write(session.terminalId(), body);
    }

    @Jt808RequestHandlerMapping(messageIds = 0x1212)
    @Jt808ResponseBody(messageId = 0x9212)
    public Mono<BuiltinMessage9212> processMsg0x1212(Jt808RequestEntity<BuiltinMessage1212> request, Jt808Session session) {
        if (request.getServerType() != Jt808ServerType.ATTACHMENT_SERVER) {
            return Mono.empty();
        }
        final BuiltinMessage1212 body = request.getBody();
        // 0x1212 表示终端已发送完毕。校验通过并保留本地文件后，才回复 0x9212 成功。
        return this.files.finish(session.terminalId(), body)
                .map(gaps -> gaps.isEmpty() ? completed(body) : retransmit(body, gaps))
                .onErrorResume(ex -> {
                    log.error("[0x1212] 完成附件失败，终端={}，文件={}", session.terminalId(), body.getFileName(), ex);
                    return Mono.empty();
                });
    }

    // 超出上限的区间留到终端补传后再次发送 0x1212 时继续要求。
    private static BuiltinMessage9212 retransmit(BuiltinMessage1212 body, List<AttachmentFileServiceNonblocking.Gap> gaps) {
        final var items = gaps.size() > MAX_RETRANSMIT_ITEMS ? gaps.subList(0, MAX_RETRANSMIT_ITEMS) : gaps;
        return new BuiltinMessage9212()
                .setFileName(body.getFileName())
                .setFileType(body.getFileType())
                .setUploadResult((short) 1)
                .setPackageCountToReTransmit((short) items.size())
                .setRetransmitItemList(items.stream()
                        .map(gap -> new BuiltinMessage9212.RetransmitItem().setDataOffset(gap.offset()).setDataLength(gap.length()))
                        .toList());
    }

    private static BuiltinMessage9212 completed(BuiltinMessage1212 body) {
        return new BuiltinMessage9212()
                .setFileName(body.getFileName())
                .setFileType(body.getFileType())
                .setUploadResult((short) 0)
                .setPackageCountToReTransmit((short) 0)
                .setRetransmitItemList(List.of());
    }
}
