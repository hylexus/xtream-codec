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

import io.github.hylexus.xtream.codec.ext.jt808.boot.condition.ConditionalOnJt808Server;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.request.*;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.response.BuiltinMessage8100;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.response.ServerCommonReplyMessage;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.Jt808CommandSender;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808RequestBody;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808RequestHandler;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808RequestHandlerMapping;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808ResponseBody;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ProtocolVersion;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Request;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * @author hylexus
 */
@Component
@Jt808RequestHandler
@ConditionalOnJt808Server(serverType = ConditionalOnJt808Server.ServerType.INSTRUCTION_SERVER, protocolType = ConditionalOnJt808Server.ProtocolType.ANY)
public class Jt808QuickStartRequestHandler {

    private static final Logger log = LoggerFactory.getLogger(Jt808QuickStartRequestHandler.class);
    private final Jt808CommandSender jt808CommandSender;

    public Jt808QuickStartRequestHandler(Jt808CommandSender jt808CommandSender) {
        this.jt808CommandSender = jt808CommandSender;
    }

    /**
     * 框架按消息 ID 0x0002 找到此方法，将返回的应答体编码为平台通用应答 0x8001。
     * {@code success(request)} 会把心跳的消息 ID 和流水号填入应答体，终端据此匹配原请求。
     * <p>
     * 要看请求和应答如何入库，请从 {@link io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.pubsub.EventBasedJt808RequestLifecycleListener 生命周期监听器} 开始。
     */
    @Jt808RequestHandlerMapping(messageIds = 0x0002)
    @Jt808ResponseBody(messageId = 0x8001)
    public Mono<ServerCommonReplyMessage> processMessage0002(Jt808Request request, @Jt808RequestBody BuiltinMessage0002 requestBody) {
        log.info("receive message [0x0002-{}]: {}", request.header().version(), requestBody);
        final ServerCommonReplyMessage responseBody = ServerCommonReplyMessage.success(request);
        return Mono.just(responseBody);
    }

    /**
     * 终端通用应答
     */
    @Jt808RequestHandlerMapping(messageIds = 0x0001)
    public Mono<Void> processMessage0001(Jt808Request request, @Jt808RequestBody BuiltinMessage0001 requestBody) {
        log.info("receive message [0x0001-{}]: {}", request.header().version(), requestBody);
        // 0x0001 是通用应答，原指令的消息 ID 和流水号都在应答体中。
        final Jt808CommandSender.Jt808CommandKey commandKey = Jt808CommandSender.Jt808CommandKey.of(
                request.terminalId(),
                requestBody.getServerMessageId(),
                requestBody.getServerFlowId()
        );
        this.jt808CommandSender.setClientResponse(commandKey, requestBody);
        return Mono.empty();
    }

    /**
     * 对应 {@link io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.controller.DemoCommandController#command8104 查询终端参数}。
     * 用终端号、应答消息 ID（0x0104）和原指令流水号找到等待结果的 HTTP 请求。
     */
    @Jt808RequestHandlerMapping(messageIds = 0x0104)
    public Mono<ServerCommonReplyMessage> processMessage0104(Jt808Request request, @Jt808RequestBody BuiltinMessage0104Sample2 requestBody) {
        log.info("receive message [0x0104-{}]: {}", request.header().version(), requestBody);
        // 应答体中的流水号来自平台下发的 0x8104，消息头中的流水号由终端另行分配。
        final Jt808CommandSender.Jt808CommandKey commandKey = Jt808CommandSender.Jt808CommandKey.of(
                request.terminalId(),
                request.messageId(),
                requestBody.getFlowId()
        );
        this.jt808CommandSender.setClientResponse(commandKey, requestBody);
        return Mono.just(ServerCommonReplyMessage.success(request));
    }

    @Jt808RequestHandlerMapping(messageIds = 0x0100, versions = Jt808ProtocolVersion.AUTO_DETECTION)
    @Jt808ResponseBody(messageId = 0x8100)
    public Mono<BuiltinMessage8100> processMessage0x0100(Jt808Request request, @Jt808RequestBody BuiltinMessage0100AllInOne requestBody) {
        log.info("receive message [0x0100-{}]: {}", request.header().version(), requestBody);
        log.info("{}", Thread.currentThread());
        final BuiltinMessage8100 builtinMessage8100 = new BuiltinMessage8100()
                .setClientFlowId(request.header().flowId())
                .setResult((short) 0)
                .setAuthCode("auth-code-" + request.header().version());

        return Mono.just(builtinMessage8100);
    }

    /**
     * 示例直接回复鉴权成功。实际接入时，应校验终端号与注册时签发的鉴权码是否匹配。
     */
    @Jt808RequestHandlerMapping(messageIds = 0x0102, versions = Jt808ProtocolVersion.AUTO_DETECTION)
    @Jt808ResponseBody(messageId = 0x8001)
    public Mono<ServerCommonReplyMessage> processMessage0102(Jt808Request request, @Jt808RequestBody BuiltinMessage0102AllInOne requestBody) {
        log.info("receive message [0x0102-{}]: {}", request.header().version(), requestBody);
        final ServerCommonReplyMessage responseBody = ServerCommonReplyMessage.success(request);
        return Mono.just(responseBody);
    }

}
