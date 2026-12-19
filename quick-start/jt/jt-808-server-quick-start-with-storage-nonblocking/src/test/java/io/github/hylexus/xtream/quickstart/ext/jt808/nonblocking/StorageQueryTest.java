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

package io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.domain.entity.Jt808RequestTraceLogEntity;
import io.github.hylexus.xtream.quickstart.ext.jt808.nonblocking.mapper.Jt808RequestTraceLogMapper;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.ApplicationContext;
import org.springframework.r2dbc.core.DatabaseClient;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "JT808_STORAGE_IT", matches = "true")
class StorageQueryTest {
    private static final String API = "/api/jt-808-quick-start-with-storage/v1/data-query/";

    @Autowired
    private TestRestTemplate http;

    @Test
    void queryTwoPacketsWithTheSameTimestamp(@Autowired ApplicationContext context,
                                             @Autowired Jt808RequestTraceLogMapper mapper) {
        assertThat(context.getBeansOfType(ConnectionFactory.class)).hasSize(1);
        final String trace = UUID.randomUUID().toString();
        final LocalDateTime time = LocalDateTime.now().plusDays(1);
        try {
            for (int i = 1; i <= 2; i++) {
                final String id = UUID.randomUUID().toString();
                mapper.insert(new Jt808RequestTraceLogEntity().setId(id).setRequestId(id).setTraceId(trace)
                        .setReceivedAt(time).setMessageId(0x0200).setSubpackage(true).setTotalPackage(2)
                        .setCurrentPackageNo(i).setVersion(2013).setNetType("TCP")).block();
            }
            final JsonNode first = this.page("trace-log", 1);
            final JsonNode second = this.page("trace-log", 2);
            assertThat(first.get("total").asLong()).isGreaterThanOrEqualTo(2);
            assertThat(second.get("total")).isEqualTo(first.get("total"));
            assertThat(first.at("/data/0/requestId")).isNotEqualTo(second.at("/data/0/requestId"));
            for (final JsonNode page : new JsonNode[]{first, second}) {
                final JsonNode row = page.at("/data/0");
                assertThat(row.path("traceId").asText()).isEqualTo(trace);
                assertThat(row.path("responseHex").isNull()).isTrue();
                assertThat(row.path("version").asText()).isEqualTo("V2013");
                assertThat(row.path("subpackage").asBoolean()).isTrue();
                assertThat(row.path("totalPackage").asInt()).isEqualTo(2);
            }
            assertThat(this.page("trace-log", Integer.MAX_VALUE).get("data")).isEmpty();
            assertThat(this.page("attachment-info", Integer.MAX_VALUE).get("data")).isEmpty();
        } finally {
            final String sql = "delete from jt_808_request_trace_log where trace_id = ?";
            DatabaseClient.create(context.getBean(ConnectionFactory.class)).sql(sql).bind(0, trace).then().block();
        }
    }

    private JsonNode page(String path, int number) {
        return this.http.getForObject(API + path + "?pageSize=1&pageNumber=" + number, JsonNode.class);
    }
}
