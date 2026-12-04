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

package io.github.hylexus.xtream.codec.ext.jt808.dashboard.boot.configuration;

import io.github.hylexus.xtream.codec.server.reactive.spec.impl.tcp.TcpNettyServerCustomizer;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.boot.web.embedded.netty.NettyReactiveWebServerFactory;
import org.springframework.context.annotation.Bean;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class Jt808DashboardDeploymentTest {

    @SpringBootConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    static class Application {
        private final CompletableFuture<Integer> instructionPort = new CompletableFuture<>();

        // 测试类路径也包含 Tomcat，显式为 WebFlux 选择独立部署时使用的 Netty。
        @Bean
        @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
        NettyReactiveWebServerFactory reactiveWebServerFactory() {
            return new NettyReactiveWebServerFactory();
        }

        @Bean
        TcpNettyServerCustomizer captureInstructionPort() {
            return server -> server.doOnBound(bound -> this.instructionPort.complete(bound.port()));
        }
    }

    @ParameterizedTest
    @CsvSource({"REACTIVE, true", "REACTIVE, false", "SERVLET, true", "SERVLET, false"})
    void servesProductionSessionPageAndHonorsHeatmapConfiguration(
            WebApplicationType webType, boolean heatmapEnabled,
            @TempDir Path temporaryDirectory) throws Exception {
        final Path frontend = Path.of(Objects.requireNonNull(System.getProperty("jt808.test.dashboard.ui")));
        final Path output = temporaryDirectory.resolve("browser.log");

        try (var application = new SpringApplicationBuilder(Application.class).web(webType).run(
                "--server.address=127.0.0.1",
                "--server.port=0",
                "--jt808-server.instruction-server.tcp-server.host=127.0.0.1",
                "--jt808-server.instruction-server.tcp-server.port=0",
                "--jt808-server.instruction-server.udp-server.enabled=false",
                "--jt808-server.attachment-server.tcp-server.enabled=false",
                "--jt808-server.attachment-server.udp-server.enabled=false",
                "--jt808-server.features.dashboard.metrics-heatmap.enabled=" + heatmapEnabled,
                "--jt808-server.features.dashboard.notice.title=控制台部署回归")) {
            final int port = ((WebServerApplicationContext) application).getWebServer().getPort();
            final int instructionPort = application.getBean(Application.class).instructionPort.get(5, TimeUnit.SECONDS);
            final Process browser = new ProcessBuilder("node", "test/deployment.mjs", "http://127.0.0.1:" + port,
                    Boolean.toString(heatmapEnabled), Integer.toString(instructionPort))
                    .directory(frontend.toFile())
                    .redirectErrorStream(true)
                    .redirectOutput(output.toFile())
                    .start();
            try {
                assertThat(browser.waitFor(45, TimeUnit.SECONDS))
                        .withFailMessage("浏览器验证超时：%s，热力图启用=%s%n%s", webType, heatmapEnabled, Files.readString(output))
                        .isTrue();
                assertThat(browser.exitValue())
                        .withFailMessage("浏览器验证失败：%s，热力图启用=%s%n%s", webType, heatmapEnabled, Files.readString(output))
                        .isZero();
            } finally {
                if (browser.isAlive()) {
                    browser.destroy();
                    if (!browser.waitFor(3, TimeUnit.SECONDS)) {
                        browser.destroyForcibly();
                    }
                }
            }
        }
    }
}
