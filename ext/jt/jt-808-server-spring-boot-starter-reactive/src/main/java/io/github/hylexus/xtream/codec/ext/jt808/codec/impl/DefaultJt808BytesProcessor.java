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

package io.github.hylexus.xtream.codec.ext.jt808.codec.impl;


import io.github.hylexus.xtream.codec.common.utils.FormatUtils;
import io.github.hylexus.xtream.codec.common.utils.XtreamBytes;
import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808BytesProcessor;
import io.github.hylexus.xtream.codec.ext.jt808.exception.Jt808MessageEscapeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.CompositeByteBuf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * @author hylexus
 */
public class DefaultJt808BytesProcessor implements Jt808BytesProcessor {
    private static final Logger log = LoggerFactory.getLogger(DefaultJt808BytesProcessor.class);
    private final ByteBufAllocator allocator;

    private static final byte BYTE_7D = 0x7d;
    private static final byte BYTE_7E = 0x7e;

    public DefaultJt808BytesProcessor(ByteBufAllocator allocator) {
        this.allocator = allocator;
    }

    @Override
    public ByteBuf doEscapeForReceive(ByteBuf byteBuf) throws Jt808MessageEscapeException {
        final int end = byteBuf.writerIndex();
        int from = byteBuf.readerIndex();
        int indexOf = byteBuf.indexOf(from, end, BYTE_7D);
        if (indexOf < 0) {
            return byteBuf.retain();
        }

        final List<ByteBuf> byteBufList = new ArrayList<>();
        try {
            do {
                if (indexOf + 1 == end) {
                    throw new Jt808MessageEscapeException("Incomplete JT/T 808 escape sequence at the end of the frame");
                }
                if (from < indexOf) {
                    byteBufList.add(byteBuf.retainedSlice(from, indexOf - from));
                }
                final byte next = byteBuf.getByte(indexOf + 1);
                final byte restored;
                if (next == 0x01 || next == 0x02) {
                    restored = next == 0x01 ? BYTE_7D : BYTE_7E;
                    from = indexOf + 2;
                } else {
                    log.warn("0x7d should be followed by 0x01 or 0x02, but 0x{}", FormatUtils.toHexString(next));
                    restored = BYTE_7D;
                    from = indexOf + 1;
                }
                byteBufList.add(this.allocator.buffer().writeByte(restored));
            } while ((indexOf = byteBuf.indexOf(from, end, BYTE_7D)) >= 0);

            if (from < end) {
                byteBufList.add(byteBuf.retainedSlice(from, end - from));
            }
        } catch (Throwable e) {
            XtreamBytes.releaseBufList(byteBufList);
            throw e;
        }
        return this.compose(byteBufList);
    }

    @Override
    public ByteBuf doEscapeForSend(ByteBuf byteBuf) throws Jt808MessageEscapeException {
        final int end = byteBuf.writerIndex();
        int from = byteBuf.readerIndex();
        int indexOf = this.nextIndexOf(byteBuf, from, end);
        if (indexOf < 0) {
            return byteBuf;
        }

        final List<ByteBuf> bufList = new ArrayList<>();
        try {
            do {
                if (from < indexOf) {
                    bufList.add(byteBuf.retainedSlice(from, indexOf - from));
                }
                final int escapeCode = byteBuf.getByte(indexOf) == BYTE_7D ? 0x01 : 0x02;
                bufList.add(this.allocator.buffer().writeByte(BYTE_7D).writeByte(escapeCode));
                from = indexOf + 1;
            } while ((indexOf = this.nextIndexOf(byteBuf, from, end)) >= 0);

            if (from < end) {
                bufList.add(byteBuf.retainedSlice(from, end - from));
            }
        } catch (Throwable throwable) {
            XtreamBytes.releaseBufList(bufList);
            throw throwable;
        }
        final CompositeByteBuf escaped = this.compose(bufList);
        XtreamBytes.releaseBuf(byteBuf);
        return escaped;
    }

    private CompositeByteBuf compose(List<ByteBuf> components) {
        final CompositeByteBuf result;
        try {
            result = this.allocator.compositeBuffer(components.size());
        } catch (Throwable throwable) {
            XtreamBytes.releaseBufList(components);
            throw throwable;
        }
        try {
            // Netty 接管列表中的组件。添加失败时由 Netty 释放未添加的组件。
            return result.addComponents(true, components);
        } catch (Throwable throwable) {
            XtreamBytes.releaseBuf(result);
            throw throwable;
        }
    }


    private int nextIndexOf(ByteBuf byteBuf, int from, int to) {
        final int index1 = byteBuf.indexOf(from, to, BYTE_7E);
        final int index2 = byteBuf.indexOf(from, to, BYTE_7D);
        if (index1 < 0 && index2 < 0) {
            return -1;
        }
        if (index1 < 0) {
            return index2;
        }
        if (index2 < 0) {
            return index1;
        }
        return Math.min(index1, index2);
    }

    @Override
    public byte calculateCheckSum(ByteBuf byteBuf) {
        final int end = byteBuf.writerIndex();
        byte sum = 0;
        for (int index = byteBuf.readerIndex(); index < end; index++) {
            sum ^= byteBuf.getByte(index);
        }
        return sum;
    }
}

