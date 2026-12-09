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

package io.github.hylexus.xtream.codec.ext.jt808.dashboard.actuate.request;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * @author Codex (AI)
 */
class DashboardErrorStoreAndReporterTest {

    // ---- DefaultJt808DashboardErrorStore ----

    @Test
    void firstSaveCreatesEntryWithCountOne() {
        final var store = new DefaultJt808DashboardErrorStore();
        store.save(new RuntimeException("首次错误"));
        final var map = store.asMapView();
        assertEquals(1, map.size());
        assertEquals(1L, map.get(RuntimeException.class.getName()).getCount().longValue());
    }

    @Test
    void repeatedSaveOfSameTypeIncrementsCount() {
        final var store = new DefaultJt808DashboardErrorStore();
        store.save(new RuntimeException("第一次"));
        store.save(new RuntimeException("第二次"));
        store.save(new RuntimeException("第三次"));
        final var info = store.asMapView().get(RuntimeException.class.getName());
        assertNotNull(info);
        assertEquals(3L, info.getCount().longValue());
    }

    @Test
    void differentExceptionTypesAreStoredUnderSeparateKeys() {
        final var store = new DefaultJt808DashboardErrorStore();
        store.save(new RuntimeException("运行时异常"));
        store.save(new IllegalArgumentException("非法参数"));
        final var map = store.asMapView();
        assertEquals(2, map.size());
        assertNotNull(map.get(RuntimeException.class.getName()));
        assertNotNull(map.get(IllegalArgumentException.class.getName()));
    }

    @Test
    void savedEntryCarriesLastErrorMessageAndTime() {
        final var store = new DefaultJt808DashboardErrorStore();
        store.save(new RuntimeException("错误消息"));
        final var info = store.asMapView().get(RuntimeException.class.getName());
        assertEquals("错误消息", info.getLastErrorMessage());
        assertNotNull(info.getLastErrorTime());
    }

    @Test
    void exceptionWithNullMessageIsHandledGracefully() {
        final var store = new DefaultJt808DashboardErrorStore();
        store.save(new RuntimeException((String) null));
        final var info = store.asMapView().get(RuntimeException.class.getName());
        assertNotNull(info);
        assertNull(info.getLastErrorMessage());
    }

    @Test
    void asMapViewIsUnmodifiable() {
        final var store = new DefaultJt808DashboardErrorStore();
        store.save(new RuntimeException("test"));
        final var view = store.asMapView();
        try {
            view.put("key", null);
            throw new AssertionError("应抛出 UnsupportedOperationException");
        } catch (UnsupportedOperationException ignored) {
            // 预期行为
        }
    }

    // ---- DefaultJt808DashboardErrorReporter ----

    @Test
    void reporterDelegatesToStore() {
        final var store = mock(Jt808DashboardErrorStore.class);
        final var reporter = new DefaultJt808DashboardErrorReporter(store);
        final RuntimeException ex = new RuntimeException("委托测试");
        reporter.reportError(ex);
        verify(store).save(ex);
    }

    @Test
    void reporterIntegrationWithRealStoreSavesError() {
        final var store = new DefaultJt808DashboardErrorStore();
        final var reporter = new DefaultJt808DashboardErrorReporter(store);
        reporter.reportError(new IllegalStateException("集成测试"));
        assertEquals(1, store.asMapView().size());
        assertNotNull(store.asMapView().get(IllegalStateException.class.getName()));
    }
}
