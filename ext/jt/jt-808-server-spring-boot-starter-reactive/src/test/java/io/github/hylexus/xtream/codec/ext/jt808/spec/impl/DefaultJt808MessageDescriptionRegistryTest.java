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

package io.github.hylexus.xtream.codec.ext.jt808.spec.impl;

import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808MessageDescriptionRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * @author Codex (AI)
 */
class DefaultJt808MessageDescriptionRegistryTest {

    private DefaultJt808MessageDescriptionRegistry registry;

    @BeforeEach
    void setUp() {
        this.registry = new DefaultJt808MessageDescriptionRegistry();
    }

    @Test
    void unknownMessageIdReturnsNull() {
        assertNull(this.registry.getDescription(0x9999));
    }

    @Test
    void registeredDescriptionIsRetrievable() {
        this.registry.registerDescription(0x0100, "终端注册");
        assertEquals("终端注册", this.registry.getDescription(0x0100));
    }

    @Test
    void getDescriptionWithDefaultReturnsDefaultWhenNotRegistered() {
        assertEquals("未知", this.registry.getDescription(0x9999, "未知"));
    }

    @Test
    void getDescriptionWithDefaultReturnsRegisteredValueWhenPresent() {
        this.registry.registerDescription(0x0200, "定位数据上报");
        assertEquals("定位数据上报", this.registry.getDescription(0x0200, "未知"));
    }

    @Test
    void laterRegistrationOverwritesPreviousValue() {
        this.registry.registerDescription(0x0001, "旧描述");
        this.registry.registerDescription(0x0001, "新描述");
        assertEquals("新描述", this.registry.getDescription(0x0001));
    }

    @Test
    void unregisterRemovesEntry() {
        this.registry.registerDescription(0x0100, "终端注册");
        this.registry.unregisterDescription(0x0100);
        assertNull(this.registry.getDescription(0x0100));
    }

    @Test
    void unregisterNonExistentEntryIsNoOp() {
        // 未注册的 messageId 执行 unregister 不应抛出异常
        this.registry.unregisterDescription(0x9999);
        assertNull(this.registry.getDescription(0x9999));
    }

    @Test
    void multipleEntriesAreStoredIndependently() {
        this.registry.registerDescription(0x0100, "终端注册");
        this.registry.registerDescription(0x0200, "定位数据上报");
        this.registry.registerDescription(0x8001, "平台通用应答");
        assertEquals("终端注册", this.registry.getDescription(0x0100));
        assertEquals("定位数据上报", this.registry.getDescription(0x0200));
        assertEquals("平台通用应答", this.registry.getDescription(0x8001));
    }

    @Test
    void builtinCustomizerRegistersKnownMessageIds() {
        final var customizer = new DefaultJt808MessageDescriptionRegistry.BuiltinJt808MessageDescriptionRegistry();
        customizer.customize(this.registry);
        assertEquals("终端注册", this.registry.getDescription(0x0100));
        assertEquals("终端心跳", this.registry.getDescription(0x0002));
        assertEquals("平台通用应答", this.registry.getDescription(0x8001));
        assertEquals("定位数据上报", this.registry.getDescription(0x0200));
    }

    @Test
    void builtinCustomizerHasHighestPrecedence() {
        final var customizer = new DefaultJt808MessageDescriptionRegistry.BuiltinJt808MessageDescriptionRegistry();
        assertEquals(Jt808MessageDescriptionRegistry.Jt808MessageDescriptionRegistryCustomizer.HIGHEST_PRECEDENCE, customizer.order());
    }
}
