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

package io.github.hylexus.xtream.codec.ext.jt808.dashboard.controller;

import io.github.hylexus.xtream.codec.base.web.annotation.ClientIp;
import io.github.hylexus.xtream.codec.base.web.domain.vo.PageableVo;
import io.github.hylexus.xtream.codec.base.web.exception.XtreamHttpException;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.dto.Jt808SessionQueryDto;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.Jt808DashboardSimpleValues;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.vo.Jt808SessionVo;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808AttachmentSessionManager;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808Session;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808SessionManager;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamSessionManager;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * @author hylexus
 */
@RestController
@RequestMapping("/dashboard-api/jt808/v1/session")
public class BuiltinJt808DashboardSessionController {
    private final Jt808SessionManager sessionManager;
    private final Jt808AttachmentSessionManager attachmentSessionManager;

    public BuiltinJt808DashboardSessionController(Jt808SessionManager sessionManager, Jt808AttachmentSessionManager attachmentSessionManager) {
        this.sessionManager = sessionManager;
        this.attachmentSessionManager = attachmentSessionManager;
    }

    @GetMapping("/instruction-sessions")
    public PageableVo<Jt808SessionVo> instructionSessionList(Jt808SessionQueryDto dto) {
        return this.doSearch(dto, this.sessionManager);
    }

    @GetMapping("/attachment-sessions")
    public PageableVo<Jt808SessionVo> attachmentSessionList(Jt808SessionQueryDto dto) {
        return this.doSearch(dto, this.attachmentSessionManager);
    }

    @DeleteMapping("/instruction-session/{sessionId}")
    public Mono<Map<String, Boolean>> deleteInstructionSession(@PathVariable("sessionId") String sessionId, @ClientIp String clientIp) {
        return this.closeSession(sessionId, this.sessionManager, clientIp);
    }

    @DeleteMapping("/attachment-session/{sessionId}")
    public Mono<Map<String, Boolean>> deleteAttachmentSession(@PathVariable("sessionId") String sessionId, @ClientIp String clientIp) {
        return this.closeSession(sessionId, this.attachmentSessionManager, clientIp);
    }

    private Mono<Map<String, Boolean>> closeSession(String sessionId, XtreamSessionManager<Jt808Session> manager, String clientIp) {
        return manager.getSessionById(sessionId)
                .switchIfEmpty(Mono.defer(() -> Mono.error(XtreamHttpException.notFound("No session found with sessionId: " + sessionId))))
                .map(session -> {
                    final boolean closed = manager.closeSessionById(sessionId, new Jt808DashboardSimpleValues.Jt808DashboardSessionCloseReason("ClosedByDashboardApi", clientIp));
                    return Map.of("closed", closed);
                });
    }

    private PageableVo<Jt808SessionVo> doSearch(Jt808SessionQueryDto dto, XtreamSessionManager<Jt808Session> manager) {
        final boolean descending = switch (dto.getSortDirection()) {
            case "asc" -> false;
            case "desc" -> true;
            default -> throw XtreamHttpException.badRequest("Unsupported sortDirection");
        };
        final Comparator<Jt808Session> primary = switch (dto.getSortBy()) {
            case "id" -> Comparator.comparing(Jt808Session::id);
            case "terminalId" -> Comparator.comparing(Jt808Session::terminalId);
            case "creationTime" -> Comparator.comparing(Jt808Session::creationTime);
            // 最后通信时间随报文更新，不能直接比较会话对象。
            case "lastCommunicateTime" -> null;
            default -> throw XtreamHttpException.badRequest("Unsupported sortBy");
        };

        final Predicate<Jt808Session> filter = this.createFilter(dto);
        final boolean filtered = dto.getProtocolVersion() != null || dto.getProtocolType() != null || StringUtils.hasText(dto.getKeyword());

        final long total = filtered ? manager.count(filter) : manager.count();
        final int page = dto.getPageNumber();
        final int size = dto.getPageSize();
        final long offset = (page - 1L) * size;
        if (offset >= total) {
            return PageableVo.of(total, List.of());
        }

        final List<Jt808SessionVo> list;
        if (primary == null) {
            final var byTime = Comparator.comparing(SessionSnapshot::lastCommunicateTime);
            list = manager.list()
                    .filter(filter)
                    .map(it -> new SessionSnapshot(it, it.lastCommunicateTime()))
                    .sorted((descending ? byTime.reversed() : byTime).thenComparing(it -> it.session().id()))
                    .skip(offset)
                    .limit(size)
                    .map(it -> this.convertToVo(it.session(), it.lastCommunicateTime()))
                    .toList();
        } else {
            final var order = (descending ? primary.reversed() : primary).thenComparing(Jt808Session::id);
            list = manager.list(page, size, filter, order, it -> this.convertToVo(it, it.lastCommunicateTime())).toList();
        }
        return PageableVo.of(total, list);
    }

    private record SessionSnapshot(Jt808Session session, Instant lastCommunicateTime) {
    }

    Predicate<Jt808Session> createFilter(Jt808SessionQueryDto dto) {
        Predicate<Jt808Session> predicate = it -> true;
        final var protocolVersion = dto.getProtocolVersion();
        if (protocolVersion != null) {
            predicate = predicate.and(it -> it.protocolVersion() == protocolVersion);
        }
        final var protocolType = dto.getProtocolType();
        if (protocolType != null) {
            predicate = predicate.and(it -> it.type() == protocolType);
        }
        final String keyword = dto.getKeyword();
        if (StringUtils.hasText(keyword)) {
            final String searchTerm = keyword.strip().toLowerCase(Locale.ROOT);
            predicate = predicate.and(it -> it.terminalId().toLowerCase(Locale.ROOT).contains(searchTerm)
                    || it.id().toLowerCase(Locale.ROOT).contains(searchTerm));
        }
        return predicate;
    }

    private Jt808SessionVo convertToVo(Jt808Session it, Instant lastCommunicateTime) {
        final InetSocketAddress remoteAddress = it.remoteAddress();
        final InetAddress remoteIp = remoteAddress.getAddress();
        return new Jt808SessionVo()
                .setId(it.id())
                .setTerminalId(it.terminalId())
                .setRemoteIp(remoteIp == null ? null : remoteIp.getHostAddress())
                .setRemotePort(remoteAddress.getPort())
                .setServerType(it.role())
                .setProtocolVersion(it.protocolVersion())
                .setProtocolType(it.type())
                .setCreationTime(it.creationTime())
                .setLastCommunicateTime(lastCommunicateTime)
                ;
    }
}
