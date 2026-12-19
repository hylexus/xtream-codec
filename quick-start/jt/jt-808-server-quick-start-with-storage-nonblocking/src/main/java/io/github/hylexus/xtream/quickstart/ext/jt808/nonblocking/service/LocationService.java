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

import io.github.hylexus.xtream.codec.common.utils.XtreamBytes;
import io.github.hylexus.xtream.codec.ext.jt808.boot.condition.ConditionalOnJt808Server;
import io.github.hylexus.xtream.codec.ext.jt808.boot.properties.XtreamJt808ServerProperties;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage9208;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.location.*;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.request.BuiltinMessage0200;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.Jt808CommandSender;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Session;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
@ConditionalOnJt808Server(serverType = ConditionalOnJt808Server.ServerType.INSTRUCTION_SERVER, protocolType = ConditionalOnJt808Server.ProtocolType.ANY)
public class LocationService {
    private final XtreamJt808ServerProperties serverProperties;
    private final Jt808CommandSender commandSender;
    private final String serverIp;

    public LocationService(
            XtreamJt808ServerProperties serverProperties, Jt808CommandSender commandSender,
            @Value("${demo.attachment.server-ip}") String serverIp) {
        this.serverProperties = serverProperties;
        this.commandSender = commandSender;
        this.serverIp = serverIp;
    }

    public Mono<Void> sendAlarmCommands(Jt808Session session, BuiltinMessage0200 body) {
        final var items = body.getExtraItems();
        if (items == null || items.isEmpty()) {
            return Mono.empty();
        }
        // 同一条定位报文可以带多个报警。逐条写出 0x9208，发送接口在平台侧写入完成时结束。
        return Flux.fromIterable(items.values())
                .concatMap(item -> this.sendAlarmCommand(session, item))
                .then();
    }

    private Mono<Void> sendAlarmCommand(Jt808Session session, Object item) {
        final AlarmIdentifier alarmIdentifier = switch (item) {
            case LocationItem0x64 adas -> adas.getAlarmIdentifier();
            case LocationItem0x65 dsm -> dsm.getAlarmIdentifier();
            case LocationItem0x66 tpms -> tpms.getAlarmIdentifier();
            case LocationItem0x67 bsd -> bsd.getAlarmIdentifier();
            default -> null;
        };
        if (alarmIdentifier == null) {
            return Mono.empty();
        }
        // 0x9208 告诉终端向哪里上传附件。这里要填终端能访问的地址，不能直接用监听地址 0.0.0.0。
        final BuiltinMessage9208 msg9208 = new BuiltinMessage9208();
        msg9208.setAttachmentServerIp(this.serverIp);
        msg9208.setAttachmentServerPortTcp(this.serverProperties.getAttachmentServer().getTcpServer().getPort());
        msg9208.setAttachmentServerPortUdp(this.serverProperties.getAttachmentServer().getUdpServer().getPort());
        // 原样带回终端的报警标识，平台另分配一个报警编号，终端在 0x1210 中回传。
        msg9208.setAlarmIdentifier(alarmIdentifier);
        msg9208.setAlarmNo(XtreamBytes.randomString(32));
        msg9208.setReservedByte16("0000000000000000");
        return this.commandSender.sendObject(session.id(), Mono.just(msg9208));
    }
}
