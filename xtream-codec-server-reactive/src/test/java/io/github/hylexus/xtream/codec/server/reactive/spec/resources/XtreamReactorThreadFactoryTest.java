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

package io.github.hylexus.xtream.codec.server.reactive.spec.resources;

import org.junit.jupiter.api.Test;
import reactor.core.scheduler.NonBlocking;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Codex (AI)
 */
class XtreamReactorThreadFactoryTest {

    @Test
    void threadNameContainsPrefixAndSequentialCounter() {
        final var factory = new XtreamReactorThreadFactory("test-prefix", false, false);
        final Thread t1 = factory.newThread(() -> {
        });
        final Thread t2 = factory.newThread(() -> {
        });
        assertTrue(t1.getName().startsWith("test-prefix-"));
        assertTrue(t2.getName().startsWith("test-prefix-"));
        // 计数器严格单调递增，不重复
        final long n1 = Long.parseLong(t1.getName().substring("test-prefix-".length()));
        final long n2 = Long.parseLong(t2.getName().substring("test-prefix-".length()));
        assertTrue(n2 > n1);
    }

    @Test
    void daemonFlagIsHonored() {
        final var daemon = new XtreamReactorThreadFactory("d", true, false);
        final var nonDaemon = new XtreamReactorThreadFactory("nd", false, false);
        assertTrue(daemon.newThread(() -> {
        }).isDaemon());
        assertFalse(nonDaemon.newThread(() -> {
        }).isDaemon());
    }

    @Test
    void rejectBlockingProducesNonBlockingThread() {
        final var factory = new XtreamReactorThreadFactory("nb", false, true);
        assertInstanceOf(NonBlocking.class, factory.newThread(() -> {
        }));
    }

    @Test
    void noRejectBlockingProducesPlainThread() {
        final var factory = new XtreamReactorThreadFactory("plain", false, false);
        final Thread t = factory.newThread(() -> {
        });
        assertNotNull(t);
        // 普通线程不实现 NonBlocking
        assertFalse(t instanceof NonBlocking);
    }

    @Test
    void customUncaughtExceptionHandlerIsInvoked() {
        final List<Throwable> captured = new ArrayList<>();
        final var factory = new XtreamReactorThreadFactory(
                "eh", false, false,
                (thread, throwable) -> captured.add(throwable)
        );
        final Thread t = factory.newThread(() -> {
        });
        final RuntimeException ex = new RuntimeException("测试异常");
        factory.uncaughtException(t, ex);
        assertEquals(1, captured.size());
        assertEquals(ex, captured.get(0));
    }

    @Test
    void multipleFactoriesHaveIndependentCounters() {
        final var f1 = new XtreamReactorThreadFactory("f1", false, false);
        final var f2 = new XtreamReactorThreadFactory("f1", false, false);
        final Thread a = f1.newThread(() -> {
        });
        final Thread b = f2.newThread(() -> {
        });
        // 两个独立 factory，计数器各自从 1 开始
        assertEquals("f1-1", a.getName());
        assertEquals("f1-1", b.getName());
    }

    @Test
    void threadNameCounterIsMonotonicallyIncreasing() {
        final var factory = new XtreamReactorThreadFactory("seq", false, false);
        final int count = 5;
        final long[] nums = new long[count];
        for (int i = 0; i < count; i++) {
            final String name = factory.newThread(() -> {
            }).getName();
            nums[i] = Long.parseLong(name.substring("seq-".length()));
        }
        for (int i = 1; i < count; i++) {
            assertEquals(nums[i], nums[i - 1] + 1, "计数器应严格+1");
        }
    }

    @Test
    void uncaughtExceptionOnNullHandlerIsNoOp() {
        // 三参数构造使用默认日志处理器，调用不应抛出异常
        final var factory = new XtreamReactorThreadFactory("log", false, false);
        final AtomicReference<Throwable> caught = new AtomicReference<>();
        try {
            factory.uncaughtException(Thread.currentThread(), new RuntimeException("不应抛出"));
        } catch (Exception e) {
            caught.set(e);
        }
        assertNull(caught.get());
    }
}
