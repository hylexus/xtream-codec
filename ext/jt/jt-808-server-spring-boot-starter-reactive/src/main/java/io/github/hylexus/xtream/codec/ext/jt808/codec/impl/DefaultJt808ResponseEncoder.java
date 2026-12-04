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
import io.github.hylexus.xtream.codec.core.EntityCodec;
import io.github.hylexus.xtream.codec.core.annotation.Expression;
import io.github.hylexus.xtream.codec.core.tracker.CodecTrace;
import io.github.hylexus.xtream.codec.core.tracker.CodecTraceDirection;
import io.github.hylexus.xtream.codec.core.tracker.CodecTraceNode;
import io.github.hylexus.xtream.codec.core.tracker.CodecTraceNodeKind;
import io.github.hylexus.xtream.codec.core.tracker.CodecTraceStatus;
import io.github.hylexus.xtream.codec.core.tracker.CodecTraceView;
import io.github.hylexus.xtream.codec.core.tracker.CodecTracker;
import io.github.hylexus.xtream.codec.core.type.Preset;
import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808BytesProcessor;
import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808ResponseEncoder;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.handler.Jt808ResponseBody;
import io.github.hylexus.xtream.codec.ext.jt808.spec.*;
import io.github.hylexus.xtream.codec.ext.jt808.spec.impl.DefaultJt808SubPackageProps;
import io.github.hylexus.xtream.codec.ext.jt808.utils.JtProtocolConstant;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.CompositeByteBuf;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

import static java.util.Objects.requireNonNull;

public class DefaultJt808ResponseEncoder implements Jt808ResponseEncoder {
    private static final Logger log = LoggerFactory.getLogger(DefaultJt808ResponseEncoder.class);
    protected final ByteBufAllocator allocator;
    protected final Jt808FlowIdGenerator flowIdGenerator;
    protected final EntityCodec entityCodec;
    protected final Jt808BytesProcessor messageProcessor;
    protected final Jt808MessageEncryptionHandler encryptionHandler;

    public DefaultJt808ResponseEncoder(ByteBufAllocator allocator, Jt808FlowIdGenerator flowIdGenerator, EntityCodec entityCodec, Jt808BytesProcessor messageProcessor, Jt808MessageEncryptionHandler encryptionHandler) {
        this.allocator = allocator;
        this.flowIdGenerator = flowIdGenerator;
        this.entityCodec = entityCodec;
        this.messageProcessor = messageProcessor;
        this.encryptionHandler = encryptionHandler;
    }

    @Override
    public ByteBuf encode(Object body, Jt808ProtocolVersion version, String terminalId, int flowId, Jt808ResponseBody annotation) {
        final Jt808MessageDescriber describer = this.createDescriber(version, terminalId, flowId, annotation);
        return this.encode(body, describer);
    }

    @Override
    public ByteBuf encode(Object body, Jt808ProtocolVersion version, String terminalId, Jt808ResponseBody annotation) {
        final Jt808MessageDescriber describer = this.createDescriber(version, terminalId, -1, annotation);
        return this.encode(body, describer);
    }

    @Override
    public ByteBuf encode(Object body, Jt808MessageDescriber describer) {
        final CodecTracker tracker = describer.trackers() != null ? new CodecTracker() : null;
        if (body instanceof ByteBuf byteBuf) {
            return this.doBuild(describer, byteBuf, tracker);
        }
        final ByteBuf bodyBuf = this.encodeBody(describer, body, tracker);
        return this.doBuild(describer, bodyBuf, tracker);
    }

    protected Jt808MessageDescriber createDescriber(Jt808ProtocolVersion version, String terminalId, int flowId, Jt808ResponseBody annotation) {
        final Jt808MessageDescriber describer = new Jt808MessageDescriber(annotation.messageId(), version, terminalId)
                .maxPackageSize(annotation.maxPackageSize())
                .reversedBit15InHeader(annotation.reversedBit15InHeader())
                .encryptionType(annotation.encryptionType());
        if (flowId >= 0) {
            describer.flowId(flowId);
        }
        return describer;
    }

    private Jt808FlowIdGenerator getFlowIdGenerator(Jt808MessageDescriber describer) {
        final Jt808FlowIdGenerator generator = describer.flowIdGenerator();
        return generator != null ? generator : this.flowIdGenerator;
    }

    protected ByteBuf doBuild(Jt808MessageDescriber describer, ByteBuf body, @Nullable CodecTracker tracker) {
        boolean releaseBody = true;
        try {
            final int maxPackageSize = describer.check().maxPackageSize();
            final int messageBodyLength = body.readableBytes();
            final Jt808ProtocolVersion version = requireNonNull(describer.version(), "version() is null");
            final int estimatedPackageSize = Jt808RequestHeader.messageBodyStartIndex(version, false) + messageBodyLength + 3;
            if (estimatedPackageSize <= maxPackageSize) {
                if (describer.flowId() < 0) {
                    describer.flowId(this.getFlowIdGenerator(describer).nextFlowId());
                }
                releaseBody = false;
                return this.buildPackage(tracker, describer, body, 0, 0, describer.flowId());
            }

            final int subPackageBodySize = maxPackageSize - Jt808RequestHeader.messageBodyStartIndex(version, true) - 3;
            if (subPackageBodySize <= 0) {
                throw new IllegalArgumentException("maxPackageSize() is too small for the sub-package header");
            }
            return this.buildSubPackages(describer, body, tracker, subPackageBodySize);
        } finally {
            if (releaseBody) {
                XtreamBytes.releaseBuf(body);
            }
        }
    }

    private ByteBuf buildSubPackages(Jt808MessageDescriber describer, ByteBuf body, @Nullable CodecTracker tracker, int subPackageBodySize) {
        final int messageBodyLength = body.readableBytes();
        final int bodyStart = body.readerIndex();
        final int subPackageCount = messageBodyLength % subPackageBodySize == 0
                ? messageBodyLength / subPackageBodySize
                : messageBodyLength / subPackageBodySize + 1;

        final int[] flowIds = this.getFlowIdGenerator(describer).flowIds(subPackageCount);
        final CompositeByteBuf allResponseBytes = allocator.compositeBuffer(subPackageCount);
        try {
            for (int i = 0; i < subPackageCount; i++) {
                final int offset = i * subPackageBodySize;
                final int length = Math.min(subPackageBodySize, messageBodyLength - offset);
                final int flowId = flowIds[i];
                final ByteBuf bodyData = body.retainedSlice(bodyStart + offset, length);
                final CompositeByteBuf subPackage = this.buildPackage(tracker, describer, bodyData, subPackageCount, i + 1, flowId);
                allResponseBytes.addComponent(true, subPackage);
            }
            return allResponseBytes;
        } catch (Throwable e) {
            XtreamBytes.releaseBuf(allResponseBytes);
            throw e;
        }
    }

    private CompositeByteBuf buildPackage(@Nullable CodecTracker tracker, Jt808MessageDescriber describer, ByteBuf body, int totalSubPackageCount, int currentPackageNo, int flowId) {
        final ByteBuf encryptedBody;
        try {
            // @see https://github.com/hylexus/jt-framework/issues/82
            encryptedBody = this.encryptionHandler.encryptResponseBody(describer, body);
        } catch (Throwable e) {
            XtreamBytes.releaseBuf(body);
            throw e;
        }

        final CompositeByteBuf packet = this.compositeWith(encryptedBody);
        final ByteBuf escaped;
        try {
            final int bodyLength = packet.readableBytes();
            final Jt808RequestHeader header = this.encodeMessageHeader(describer, bodyLength, totalSubPackageCount > 0, totalSubPackageCount, currentPackageNo, flowId);
            final ByteBuf headerBuf = this.allocator.buffer();
            try {
                header.encode(headerBuf);
            } catch (Throwable e) {
                XtreamBytes.releaseBuf(headerBuf);
                throw e;
            }
            packet.addComponent(true, 0, headerBuf);

            final byte checkSum = this.messageProcessor.calculateCheckSum(packet);
            // 校验码作为独立组件加入，避免直接写入触发组合缓冲区扩容。
            packet.addComponent(true, this.allocator.buffer(1, 1).writeByte(checkSum));
            packet.resetReaderIndex();
            if (log.isDebugEnabled()) {
                log.debug("- <<<<<<<<<<<<<<< ({}--{}) {}/{}: 7E{}7E",
                        FormatUtils.toHexString(describer.messageId(), 4),
                        packet.readableBytes() + 2,
                        Math.max(currentPackageNo, 1), Math.max(totalSubPackageCount, 1),
                        FormatUtils.toHexString(packet)
                );
            }
            if (tracker != null) {
                this.updateTracker(describer, totalSubPackageCount, currentPackageNo, tracker, packet, header, bodyLength, checkSum);
            }
            escaped = this.messageProcessor.doEscapeForSend(packet);
        } catch (Throwable e) {
            XtreamBytes.releaseBuf(packet);
            throw e;
        }
        return this.frameEscapedPacket(tracker, describer, totalSubPackageCount, currentPackageNo, escaped);
    }

    private CompositeByteBuf frameEscapedPacket(@Nullable CodecTracker tracker, Jt808MessageDescriber describer, int totalSubPackageCount, int currentPackageNo, ByteBuf escaped) {
        final CompositeByteBuf frame = this.compositeWith(escaped);
        try {
            if (tracker != null) {
                final Jt808MessageDescriber.Tracker last = Objects.requireNonNull(describer.trackers()).getLast();
                last.setEscapedHexString("7e" + FormatUtils.toHexString(escaped) + "7e");
            }
            if (log.isDebugEnabled()) {
                log.debug("+ <<<<<<<<<<<<<<< ({}--{}) {}/{}: 7E{}7E",
                        FormatUtils.toHexString(describer.messageId(), 4),
                        escaped.readableBytes() + 2,
                        Math.max(currentPackageNo, 1), Math.max(totalSubPackageCount, 1),
                        FormatUtils.toHexString(escaped)
                );
            }
            frame.addComponent(true, 0, this.allocator.buffer(1).writeByte(JtProtocolConstant.PACKAGE_DELIMITER));
            frame.addComponent(true, this.allocator.buffer(1).writeByte(JtProtocolConstant.PACKAGE_DELIMITER));
            return frame;
        } catch (Throwable e) {
            XtreamBytes.releaseBuf(frame);
            throw e;
        }
    }

    // 先接管正文或转义结果，后续失败时统一释放。头插只移动一个组件引用。
    private CompositeByteBuf compositeWith(ByteBuf content) {
        CompositeByteBuf composite = null;
        try {
            // 组包是头、正文、校验码，封帧是分隔符、转义结果、分隔符，各有三个直接子组件。
            composite = this.allocator.compositeBuffer(3);
            return composite.addComponent(true, content);
        } catch (Throwable e) {
            // 一旦调用 addComponent，由 Netty 负责释放传入的组件。
            XtreamBytes.releaseBuf(composite == null ? content : composite);
            throw e;
        }
    }

    private void updateTracker(
            Jt808MessageDescriber describer, int totalSubPackageCount, int currentPackageNo, CodecTracker tracker,
            ByteBuf message, Jt808RequestHeader jt808RequestHeader, int bodyLength, byte checkSum) {

        final Jt808MessageDescriber.Tracker responseTracker = new Jt808MessageDescriber.Tracker();
        Objects.requireNonNull(describer.trackers()).add(responseTracker);
        responseTracker.setRawHexString("7e" + FormatUtils.toHexString(message) + "7e");

        final Header header = new Header(jt808RequestHeader);
        final CodecTracker headerTracker = new CodecTracker();
        final ByteBuf tempHeaderBuffer = allocator.buffer();
        try {
            this.entityCodec.encode(describer.version().versionValue(), header, tempHeaderBuffer, headerTracker);
        } finally {
            XtreamBytes.releaseBuf(tempHeaderBuffer);
        }

        final CodecTrace details = new CodecTrace()
                .setDirection(CodecTraceDirection.ENCODE)
                .setEntityClass("VirtualEntity")
                .setPayloadHex(FormatUtils.toHexString(message));
        details.getRoot()
                .setByteRange(0, message.readableBytes())
                .setStatus(CodecTraceStatus.SUCCESS);

        // 1. header
        final int headerLength = message.readableBytes() - bodyLength - 1;
        final CodecTraceNode headerNode = addVirtualEntity(details.getRoot(), "header", "消息头", message, 0, headerLength);
        copyChildren(headerTracker.getTrace().getRoot(), headerNode, 0);

        // 2. body
        final int bodyStart = headerLength;
        final int bodyEnd = bodyStart + bodyLength;
        if (totalSubPackageCount == 0 && currentPackageNo == 0) {
            final CodecTraceNode bodyNode = addVirtualEntity(details.getRoot(), "body", "消息体", message, bodyStart, bodyEnd);
            copyChildren(tracker.getTrace().getRoot(), bodyNode, bodyStart);
        } else {
            addVirtualField(details.getRoot(), "body", "消息体", "ByteBuf", null, message, bodyStart, bodyEnd);
        }

        // 3. checkSum
        addVirtualField(details.getRoot(), "checkSum", "校验码", "java.lang.Byte", checkSum, message, bodyEnd, bodyEnd + 1);
        responseTracker.setDetails(CodecTraceView.from(details));
    }

    private static CodecTraceNode addVirtualEntity(CodecTraceNode parent, String name, String fieldDesc, ByteBuf source, int start, int end) {
        final CodecTraceNode node = new CodecTraceNode(CodecTraceNodeKind.VIRTUAL_ENTITY, name, parent)
                .setJavaType("VirtualEntity")
                .setHex(FormatUtils.toHexString(source, start, end - start))
                .setByteRange(start, end)
                .setStatus(CodecTraceStatus.SUCCESS)
                .putAttribute("fieldDesc", fieldDesc);
        parent.addChild(node);
        return node;
    }

    private static CodecTraceNode addVirtualField(CodecTraceNode parent, String name, String fieldDesc, String javaType, @Nullable Object value, ByteBuf source, int start, int end) {
        final CodecTraceNode node = new CodecTraceNode(CodecTraceNodeKind.VIRTUAL_FIELD, name, parent)
                .setJavaType(javaType)
                .setValue(value)
                .setHex(FormatUtils.toHexString(source, start, end - start))
                .setByteRange(start, end)
                .setStatus(CodecTraceStatus.SUCCESS)
                .putAttribute("fieldDesc", fieldDesc);
        parent.addChild(node);
        return node;
    }

    private static void copyChildren(CodecTraceNode sourceRoot, CodecTraceNode targetParent, int offset) {
        for (final CodecTraceNode sourceChild : sourceRoot.getChildren()) {
            copyNode(sourceChild, targetParent, offset);
        }
    }

    private static CodecTraceNode copyNode(CodecTraceNode source, CodecTraceNode targetParent, int offset) {
        final CodecTraceNode target = new CodecTraceNode(source.getKind(), source.getName(), targetParent)
                .setJavaType(source.getJavaType())
                .setProcessorType(source.getProcessorType())
                .setValue(source.getValue())
                .setHex(source.getHex())
                .setByteRange(shift(source.getByteStart(), offset), shift(source.getByteEnd(), offset))
                .setStatus(source.getStatus());
        target.getAttributes().putAll(source.getAttributes());
        target.getDiagnostics().addAll(source.getDiagnostics());
        targetParent.addChild(target);
        for (final CodecTraceNode sourceChild : source.getChildren()) {
            copyNode(sourceChild, target, offset);
        }
        return target;
    }

    private static @Nullable Integer shift(@Nullable Integer value, int offset) {
        return value == null ? null : value + offset;
    }

    private ByteBuf encodeBody(Jt808MessageDescriber describer, Object entity, @Nullable CodecTracker tracker) {
        if (entity instanceof ByteBuf byteBuf) {
            return byteBuf;
        }
        final ByteBuf buffer = allocator.buffer();
        try {
            final int version = describer.version().versionValue();
            this.entityCodec.encode(version, entity, buffer, tracker);
        } catch (Throwable e) {
            XtreamBytes.releaseBuf(buffer);
            throw e;
        }
        return buffer;
    }

    private Jt808RequestHeader encodeMessageHeader(Jt808MessageDescriber response, int bodyLength, boolean hasSubPackage, int totalSubPkgCount, int currentSubPkgNo, int flowId) {
        return Jt808RequestHeader.newBuilder()
                .version(response.version())
                .messageId(response.messageId())
                .messageBodyProps(Jt808RequestHeader.Jt808MessageBodyProps.newBuilder()
                        .messageBodyLength(bodyLength)
                        .encryptionType(response.encryptionType())
                        .hasSubPackage(hasSubPackage)
                        .versionIdentifier(response.version())
                        .reversedBit15(response.reversedBit15InHeader())
                        .build()
                )
                .subPackage(new DefaultJt808SubPackageProps(totalSubPkgCount, currentSubPkgNo))
                .terminalId(response.terminalId())
                .flowId(flowId)
                .build();
    }

    public static class Header {
        @SuppressWarnings({"unused", "NullAway.Init"})
        public Header() {
        }

        public Header(Jt808RequestHeader header) {
            this.messageId = header.messageId();
            this.messageBodyProps = header.messageBodyProps().intValue();
            this.protocolVersion = header.version().versionBit();
            this.terminalId = header.terminalId();
            this.serialNo = header.flowId();
            final Jt808RequestHeader.Jt808SubPackageProps subPackage = header.subPackage();
            if (subPackage != null) {
                this.subPackageProps = new SubPackageProps()
                        .setTotalSubPackageCount(subPackage.totalSubPackageCount())
                        .setCurrentPackageNo(subPackage.currentPackageNo());
            }
        }

        public boolean hasVersionField() {
            return Jt808RequestHeader.Jt808MessageBodyProps.from(this.messageBodyProps).versionIdentifier() == 1;
        }

        // for Aviator
        @SuppressWarnings("unused")
        public boolean isHasVersionField() {
            return hasVersionField();
        }

        @Preset.JtStyle.Word(desc = "消息 ID")
        private int messageId;

        // byte[2-4)    消息体属性 word(16)
        @Preset.JtStyle.Word(desc = "消息体属性")
        private int messageBodyProps;

        // byte[4]     协议版本号
        // @Preset.JtStyle.Byte(condition = "hasVersionField()", desc = "协议版本号(V2019+)")
        @Preset.JtStyle.Byte(
                conditions = @Expression(
                        spel = "hasVersionField()",
                        mvel = "self.hasVersionField()",
                        aviator = "self.hasVersionField"
                ),
                desc = "协议版本号(V2019+)"
        )
        private short protocolVersion;

        // byte[5-15)    终端手机号或设备ID bcd[10]
        @Preset.JtStyle.Bcd(lengthExpression = "hasVersionField() ? 10 : 6", desc = "终端手机号或设备 ID")
        private String terminalId;

        // byte[15-17)    消息流水号 word(16)
        @Preset.JtStyle.Word(desc = "消息流水号")
        private int serialNo;

        // byte[17-21)    消息包封装项
        // @Preset.JtStyle.Object(condition = "hasSubPackage()", desc = "消息包封装项")
        @Preset.JtStyle.Object(
                conditions = @Expression(
                        spel = "hasSubPackage()",
                        mvel = "self.hasSubPackage()",
                        aviator = "self.hasSubPackage"
                ),
                desc = "消息包封装项"
        )
        private @Nullable SubPackageProps subPackageProps;

        // bit[0-9] 0000,0011,1111,1111(3FF)(消息体长度)
        public int msgBodyLength() {
            return messageBodyProps & 0x3ff;
        }

        // bit[13] 0010,0000,0000,0000(2000)(是否有子包)
        public boolean hasSubPackage() {
            // return ((msgBodyProperty & 0x2000) >> 13) == 1;
            return (messageBodyProps & 0x2000) > 0;
        }

        // for Aviator
        public boolean isHasSubPackage() {
            // return ((msgBodyProperty & 0x2000) >> 13) == 1;
            return (messageBodyProps & 0x2000) > 0;
        }

        public int getMessageId() {
            return messageId;
        }

        public Header setMessageId(int messageId) {
            this.messageId = messageId;
            return this;
        }

        public int getMessageBodyProps() {
            return messageBodyProps;
        }

        public Header setMessageBodyProps(int messageBodyProps) {
            this.messageBodyProps = messageBodyProps;
            return this;
        }

        public short getProtocolVersion() {
            return protocolVersion;
        }

        public Header setProtocolVersion(short protocolVersion) {
            this.protocolVersion = protocolVersion;
            return this;
        }

        public String getTerminalId() {
            return terminalId;
        }

        public Header setTerminalId(String terminalId) {
            this.terminalId = terminalId;
            return this;
        }

        public int getSerialNo() {
            return serialNo;
        }

        public Header setSerialNo(int serialNo) {
            this.serialNo = serialNo;
            return this;
        }

        public @Nullable SubPackageProps getSubPackageProps() {
            return subPackageProps;
        }

        public Header setSubPackageProps(SubPackageProps subPackageProps) {
            this.subPackageProps = subPackageProps;
            return this;
        }
    }

    public static class SubPackageProps {
        @Preset.JtStyle.Word(desc = "消息总包数")
        private int totalSubPackageCount;

        @Preset.JtStyle.Word(desc = "包序号")
        private int currentPackageNo;

        public int getTotalSubPackageCount() {
            return totalSubPackageCount;
        }

        public SubPackageProps setTotalSubPackageCount(int totalSubPackageCount) {
            this.totalSubPackageCount = totalSubPackageCount;
            return this;
        }

        public int getCurrentPackageNo() {
            return currentPackageNo;
        }

        public SubPackageProps setCurrentPackageNo(int currentPackageNo) {
            this.currentPackageNo = currentPackageNo;
            return this;
        }
    }

}
