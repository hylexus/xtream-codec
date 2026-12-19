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

import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.mapper.Jt808AlarmAttachmentInfoMapper;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.service.ObjectStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

@RestController
@RequiredArgsConstructor
public class AttachmentPreviewController {
    private final Jt808AlarmAttachmentInfoMapper mapper;
    private final ObjectStorageService storage;

    @GetMapping("/api/jt-808-quick-start-with-storage/v1/data-query/attachment-info/{id}/preview")
    public Mono<Void> preview(
            @PathVariable String id, @RequestHeader(value = "Range", required = false) String range,
            ServerHttpResponse response) {
        return this.mapper.findObjectKey(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND)))
                .flatMap(key -> this.storage.read(key, range))
                .flatMap(stream -> {
                    final GetObjectResponse metadata = stream.response();
                    final HttpHeaders headers = response.getHeaders();
                    response.setStatusCode(metadata.contentRange() == null ? HttpStatus.OK : HttpStatus.PARTIAL_CONTENT);
                    headers.setContentLength(metadata.contentLength());
                    headers.set(HttpHeaders.CONTENT_TYPE, metadata.contentType());
                    headers.set(HttpHeaders.ACCEPT_RANGES, "bytes");
                    headers.set("X-Content-Type-Options", "nosniff");
                    headers.set("Content-Security-Policy", "sandbox");
                    if (metadata.contentRange() != null) {
                        headers.set(HttpHeaders.CONTENT_RANGE, metadata.contentRange());
                    }
                    final Flux<DataBuffer> contents = Flux.from(stream).map(response.bufferFactory()::wrap);
                    return response.writeWith(contents);
                })
                .onErrorMap(S3Exception.class, AttachmentPreviewController::storageError);
    }

    private static ResponseStatusException storageError(S3Exception ex) {
        final HttpStatus status = switch (ex.statusCode()) {
            case 404 -> HttpStatus.NOT_FOUND;
            case 416 -> HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE;
            default -> HttpStatus.BAD_GATEWAY;
        };
        return new ResponseStatusException(status);
    }
}
