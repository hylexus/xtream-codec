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

package io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.controller;

import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.mapper.Jt808AlarmAttachmentInfoMapper;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.service.ObjectStorageService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;

@RestController
@RequiredArgsConstructor
public class AttachmentPreviewController {
    private final Jt808AlarmAttachmentInfoMapper mapper;
    private final ObjectStorageService storage;

    @GetMapping("/api/jt-808-quick-start-with-storage/v1/data-query/attachment-info/{id}/preview")
    public void preview(
            @PathVariable String id, @RequestHeader(value = "Range", required = false) String range,
            HttpServletResponse response) throws IOException {
        final String key = this.mapper.findObjectKey(id);
        if (key == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        try (final ResponseInputStream<GetObjectResponse> stream = this.storage.read(key, range)) {
            final GetObjectResponse metadata = stream.response();
            response.setContentLengthLong(metadata.contentLength());
            response.setContentType(metadata.contentType());
            response.setHeader(HttpHeaders.ACCEPT_RANGES, "bytes");
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("Content-Security-Policy", "sandbox");
            if (metadata.contentRange() != null) {
                response.setStatus(HttpStatus.PARTIAL_CONTENT.value());
                response.setHeader(HttpHeaders.CONTENT_RANGE, metadata.contentRange());
            }
            try {
                stream.transferTo(response.getOutputStream());
            } catch (IOException ex) {
                stream.abort();
                throw ex;
            }
        } catch (S3Exception ex) {
            throw storageError(ex);
        }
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
