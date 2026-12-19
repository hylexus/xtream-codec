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

import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.configuration.S3Configuration;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.utils.ContentTypeDetector;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import software.amazon.awssdk.core.async.AsyncResponseTransformer;
import software.amazon.awssdk.core.async.ResponsePublisher;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.nio.file.Path;

@Service
@RequiredArgsConstructor
public class ObjectStorageService implements ApplicationRunner {
    private final S3AsyncClient client;
    private final S3Configuration.Settings settings;

    @Override
    public void run(ApplicationArguments args) {
        // 仅在应用启动时等待私有桶就绪
        try {
            Mono.fromFuture(this.client.headBucket(b -> b.bucket(this.settings.bucket()))).block();
        } catch (S3Exception ex) {
            if (ex.statusCode() != 404) {
                throw ex;
            }
            Mono.fromFuture(this.client.createBucket(b -> b.bucket(this.settings.bucket()))).block();
        }
    }

    public Mono<Void> upload(Path file, String key, String fileName) {
        final String type = ContentTypeDetector.detectContentType(fileName);
        return Mono.fromFuture(() -> this.client.putObject(b -> b.bucket(this.settings.bucket()).key(key).contentType(type), file)).then();
    }

    public Mono<ResponsePublisher<GetObjectResponse>> read(String key, @Nullable String range) {
        return Mono.fromFuture(
                () -> this.client.getObject(b -> b.bucket(this.settings.bucket()).key(key).range(range), AsyncResponseTransformer.toPublisher())
        );
    }
}
