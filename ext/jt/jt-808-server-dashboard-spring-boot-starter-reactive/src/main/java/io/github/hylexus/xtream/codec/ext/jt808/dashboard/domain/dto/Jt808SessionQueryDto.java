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

package io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.dto;

import io.github.hylexus.xtream.codec.base.web.domain.dto.PageableDto;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808ProtocolVersion;
import io.github.hylexus.xtream.codec.server.reactive.spec.XtreamInbound;
import org.jspecify.annotations.Nullable;

import java.util.StringJoiner;

public class Jt808SessionQueryDto extends PageableDto {
    private @Nullable String keyword;
    private @Nullable Jt808ProtocolVersion protocolVersion;
    private XtreamInbound.@Nullable Type protocolType;
    private String sortBy = "creationTime";
    private String sortDirection = "desc";

    public String getSortBy() {
        return this.sortBy;
    }

    public Jt808SessionQueryDto setSortBy(String sortBy) {
        this.sortBy = sortBy;
        return this;
    }

    public String getSortDirection() {
        return this.sortDirection;
    }

    public Jt808SessionQueryDto setSortDirection(String sortDirection) {
        this.sortDirection = sortDirection;
        return this;
    }

    public @Nullable String getKeyword() {
        return keyword;
    }

    public Jt808SessionQueryDto setKeyword(@Nullable String keyword) {
        this.keyword = keyword;
        return this;
    }

    public @Nullable Jt808ProtocolVersion getProtocolVersion() {
        return protocolVersion;
    }

    public Jt808SessionQueryDto setProtocolVersion(@Nullable Jt808ProtocolVersion protocolVersion) {
        this.protocolVersion = protocolVersion;
        return this;
    }

    public XtreamInbound.@Nullable Type getProtocolType() {
        return protocolType;
    }

    public Jt808SessionQueryDto setProtocolType(XtreamInbound.@Nullable Type protocolType) {
        this.protocolType = protocolType;
        return this;
    }

    @Override
    public String toString() {
        return new StringJoiner(", ", Jt808SessionQueryDto.class.getSimpleName() + "[", "]")
                .add("keyword='" + keyword + "'")
                .add("protocolVersion=" + protocolVersion)
                .add("protocolType=" + protocolType)
                .add("sortBy=" + this.sortBy)
                .add("sortDirection=" + this.sortDirection)
                .toString();
    }
}
