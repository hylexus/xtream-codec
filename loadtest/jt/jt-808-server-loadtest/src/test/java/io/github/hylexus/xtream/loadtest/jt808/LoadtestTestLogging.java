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

package io.github.hylexus.xtream.loadtest.jt808;

import ch.qos.logback.classic.AsyncAppender;
import ch.qos.logback.classic.Logger;
import org.slf4j.LoggerFactory;

final class LoadtestTestLogging {
    private LoadtestTestLogging() {
    }

    static void stopFileAppender() {
        final var root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        if (root.getAppender("LOADTEST_ASYNC") instanceof AsyncAppender appender) {
            root.detachAppender(appender);
            // 等待异步队列写完并关闭日志文件，再让 JUnit 清理临时目录。
            appender.setMaxFlushTime(0);
            appender.stop();
        }
    }
}
