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

package io.github.hylexus.xtream.codec.ext.jt808.codec;

import io.github.hylexus.xtream.codec.ext.jt808.exception.Jt808MessageEscapeException;
import io.netty.buffer.ByteBuf;

/**
 * @author hylexus
 */
public interface Jt808BytesProcessor {

    /**
     * 对请求消息的可读字节执行反转义
     *
     * @param byteBuf 请求消息, 不包含分隔符 {@code 0x7e}
     * @return 转义之后的消息
     * @throws Jt808MessageEscapeException 可读区间以未完成的 {@code 0x7d} 转义序列结束
     * @implNote 调用方仍持有入参引用，成功时还需释放返回结果持有的一份引用。
     */
    ByteBuf doEscapeForReceive(ByteBuf byteBuf) throws Jt808MessageEscapeException;

    /**
     * 对响应消息的可读字节执行转义
     *
     * @param byteBuf 响应给客户端的消息, 不包含分隔符 {@code 0x7e}
     * @return 转义之后的消息
     * @implNote 成功返回新缓冲区时释放入参持有的一份引用。原样返回或失败时保留该引用，由调用方处理。
     */
    ByteBuf doEscapeForSend(ByteBuf byteBuf) throws Jt808MessageEscapeException;

    /**
     * 对传入缓冲区的可读字节逐个异或。计算时保留缓冲区的读写索引和读标记。
     *
     * @param byteBuf 请求消息/响应消息
     * @return 检验码
     */
    byte calculateCheckSum(ByteBuf byteBuf);
}
