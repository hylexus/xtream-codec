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

package io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.controller;

import io.github.hylexus.xtream.codec.base.web.domain.dto.PageableDto;
import io.github.hylexus.xtream.codec.base.web.domain.vo.PageableVo;
import io.github.hylexus.xtream.codec.ext.jt808.boot.properties.XtreamJt808ServerProperties;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.domain.vo.Jt808AlarmAttachmentInfoVo;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.domain.vo.Jt808TraceLogVo;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.service.AttachmentInfoService;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.service.TraceLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/jt-808-quick-start-with-storage/v1/data-query")
public class DemoQueryController {
    private final AttachmentInfoService attachments;
    private final TraceLogService logs;
    private final XtreamJt808ServerProperties properties;

    @GetMapping("/server-config")
    public Map<String, Object> serverConfig(@Value("${server.port}") int port) {
        final var instruction = this.properties.getInstructionServer();
        final var attachment = this.properties.getAttachmentServer();
        return Map.of(
                "server", Map.of("port", port, "type", "REACTIVE"),
                "jt808", Map.of(
                        "instructionServer", Map.of("tcpServer", endpoint(instruction.getTcpServer()), "udpServer", endpoint(instruction.getUdpServer())),
                        "attachmentServer", Map.of("tcpServer", endpoint(attachment.getTcpServer()), "udpServer", endpoint(attachment.getUdpServer()))
                )
        );
    }

    private static Map<String, Object> endpoint(XtreamJt808ServerProperties.BaseServerProps server) {
        return Map.of("enabled", server.isEnabled(), "host", server.getHost(), "port", server.getPort());
    }

    @GetMapping("/attachment-info")
    public Mono<PageableVo<Jt808AlarmAttachmentInfoVo>> alarmInfo(@Validated PageableDto dto) {
        return this.attachments.listAlarmAttachmentInfo(dto);
    }

    @GetMapping("/trace-log")
    public Mono<PageableVo<Jt808TraceLogVo>> traceLog(@Validated PageableDto dto) {
        return this.logs.listTraceLog(dto);
    }
}
