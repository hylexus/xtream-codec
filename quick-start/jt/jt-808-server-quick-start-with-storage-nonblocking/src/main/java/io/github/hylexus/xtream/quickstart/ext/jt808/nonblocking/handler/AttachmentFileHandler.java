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

package io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.handler;

import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.*;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.response.ServerCommonReplyMessage;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808RequestBody;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808RequestHandler;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808RequestHandlerMapping;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808ResponseBody;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808RequestEntity;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ServerType;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.service.AttachmentFileService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 终端收到 0x9208 后，向附件服务发送 0x1210 登记本次报警的文件清单。
 * 每个文件先用 0x1211 开始上传，再用 0x30316364 传输分片，最后用 0x1212 通知平台接收完毕。
 * <p>
 * 只有 {@link AttachmentFileService#finish} 校验通过、文件上传到 RustFS 且附件信息写入 MySQL 后，
 * 才回复 0x9212 上传成功。分片没收齐时回复 0x9212 要求终端补传缺失的区间，终端补传后再发 0x1212。
 * 校验失败或存储失败时不回复，终端超时后可以重发 0x1212。
 *
 * @author hylexus
 * @author Codex (AI)
 */
@Component
@Jt808RequestHandler
@RequiredArgsConstructor
public class AttachmentFileHandler {
    private static final Logger log = LoggerFactory.getLogger(AttachmentFileHandler.class);
    // 0x9212 的补传数据包数量只有一个字节，一次最多要求补传 255 个区间。
    private static final int MAX_RETRANSMIT_ITEMS = 255;
    private final AttachmentFileService files;

    @Jt808RequestHandlerMapping(messageIds = 0x1210)
    @Jt808ResponseBody(messageId = 0x8001)
    public Mono<ServerCommonReplyMessage> register(Jt808RequestEntity<BuiltinMessage1210> request) {
        if (request.getServerType() != Jt808ServerType.ATTACHMENT_SERVER) {
            log.error("[0x1210] 不应该由指令服务器对应的端口处理");
            return Mono.just(ServerCommonReplyMessage.of(request, (byte) 3));
        }
        this.files.register(request.getHeader().terminalId(), request.getBody());
        return Mono.just(ServerCommonReplyMessage.success(request));
    }

    @Jt808RequestHandlerMapping(messageIds = 0x1211)
    @Jt808ResponseBody(messageId = 0x8001)
    public Mono<ServerCommonReplyMessage> start(Jt808RequestEntity<BuiltinMessage1211> request) {
        if (request.getServerType() != Jt808ServerType.ATTACHMENT_SERVER) {
            log.error("[0x1211] 不应该由指令服务器对应的端口处理");
            return Mono.just(ServerCommonReplyMessage.of(request, (byte) 3));
        }
        return this.files.start(request.getHeader().terminalId(), request.getBody())
                .thenReturn(ServerCommonReplyMessage.success(request))
                .onErrorResume(ex -> {
                    log.error("准备附件失败，终端={}，文件={}", request.getHeader().terminalId(), request.getBody().getFileName(), ex);
                    return Mono.just(ServerCommonReplyMessage.of(request, (byte) 1));
                });
    }

    @Jt808RequestHandlerMapping(messageIds = 0x30316364, desc = "苏标扩展码流")
    public Mono<Void> write(Jt808Request request, @Jt808RequestBody BuiltinMessage30316364 body) {
        return this.files.write(request.terminalId(), body);
    }

    @Jt808RequestHandlerMapping(messageIds = 0x1212)
    @Jt808ResponseBody(messageId = 0x9212)
    public Mono<BuiltinMessage9212> finish(Jt808RequestEntity<BuiltinMessage1212> request) {
        if (request.getServerType() != Jt808ServerType.ATTACHMENT_SERVER) {
            log.error("[0x1212] 不应该由指令服务器对应的端口处理");
            return Mono.empty();
        }
        final String terminal = request.getHeader().terminalId();
        final BuiltinMessage1212 body = request.getBody();
        return this.files.finish(terminal, body)
                .map(gaps -> gaps.isEmpty() ? completed(body) : retransmit(body, gaps))
                .onErrorResume(ex -> {
                    log.error("保存附件失败，终端={}，文件={}", terminal, body.getFileName(), ex);
                    return Mono.empty();
                });
    }

    // 超出上限的区间留到终端补传后再次发送 0x1212 时继续要求。
    private static BuiltinMessage9212 retransmit(BuiltinMessage1212 body, List<AttachmentFileService.Gap> gaps) {
        final List<AttachmentFileService.Gap> items = gaps.size() > MAX_RETRANSMIT_ITEMS ? gaps.subList(0, MAX_RETRANSMIT_ITEMS) : gaps;
        return new BuiltinMessage9212()
                .setFileName(body.getFileName())
                .setFileType(body.getFileType())
                .setUploadResult((short) 1)
                .setPackageCountToReTransmit((short) items.size())
                .setRetransmitItemList(items.stream()
                        .map(gap -> new BuiltinMessage9212.RetransmitItem().setDataOffset(gap.offset()).setDataLength(gap.length()))
                        .toList()
                );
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
