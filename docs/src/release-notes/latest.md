---
icon: code-branch
article: false
---

# Latest

## 0.11.0 (2027-01-01)

### 🎯 Highlights

- 新增[动态二进制编解码](../guide/core/dynamic/README.md)。用 JSON 或 Java 描述协议字段，无需为每种报文编写实体类
- 新增独立调试工具 [Xtream Codec Studio](../guide/core/dynamic/studio.md)。在浏览器中编辑报文结构、执行编解码，并从 Trace 定位到原始报文中每个字段占用的字节和位
- JT/T 808 Dashboard 支持在切换页面时持续监控单个终端的收发链路，还可以按小时查看最近 7 天的请求数和在线会话峰值

### ⚠️ Breaking Changes

- **注解驱动解码**遇到必需字段缺失或字节不足时，无论是否开启 Trace，都会抛出 `IndexOutOfBoundsException`。此前依赖返回部分对象的调用方，请在报文收齐后再解码，或为可选字段声明生效条件。合法的零长度字段仍由对应编解码器处理
- **Java API** 中 `PageableDto#getOffset()` 的返回类型由 `int` 改为 `long`，`DataWrapperFieldCodes.INSTANCE_STRING_UTF_8` 的类型由 `DwordWrapperFieldCodec` 更正为 `StringWrapperUtf8FieldCodec`。直接引用这两个 API 的代码需检查类型并重新编译
- 移除 **JT/T 808 旧版调试前端**。Dashboard 实体编码接口对 `bodyClass=dataField` 返回 HTTP 400。请使用 Dashboard 调试已注册的实体，使用 Studio 编辑动态报文
- **Dashboard 会话查询**将参数 `terminalId` 改为 `keyword`，可搜索终端号或会话 ID。移除 `serverType`，请分别调用指令或附件会话接口
- **带存储示例**的阻塞版和非阻塞版统一使用 MySQL 和 RustFS，移除多库配置和旧版 Docker 启动目录。升级前请备份数据库和对象，使用新数据卷启动。旧数据不会自动迁移，请勿直接挂载旧 MySQL 或 MinIO 数据卷

Dashboard 以下页面的旧地址已移除。请保留原部署前缀，更新收藏和外部链接。

| 页面             | 原路径         | 新路径                  |
|------------------|----------------|-------------------------|
| 指令服务在线会话 | `/instruction` | `/sessions/instruction` |
| 附件服务在线会话 | `/attachment`  | `/sessions/attachment`  |
| 事件订阅         | `/subscriber`  | `/events/subscribers`   |
| 请求映射         | `/mappings`    | `/request-mappings`     |
| 线程转储         | `/dump`        | `/thread-dumps`         |
| 调度器指标       | `/threads`     | `/schedulers`           |

### ⭐ New Features

#### 动态编解码与 Studio

- 支持位字段、大小端、嵌套对象、数组、TLV、条件分支和多版本报文。编码时可自动回填长度、统计集合项数并生成校验和
- `DynamicCompiler.compile(schema)` 可将协议定义编译为可并发复用的执行计划。编解码失败时可通过字段路径和位偏移定位问题
- Studio 支持在可视化编辑器和 DSL JSON 之间切换，导入导出报文与工作区。可通过单文件 JAR 或 Docker 独立部署，使用本地文件或 SQLite 保存报文

#### JT/T 808

- Dashboard 可按协议版本、TCP / UDP 筛选会话，查看客户端 IP 和源端口。会话、事件订阅、调度器、编解码器和类元数据列表支持按列排序
- 链路监控面板收起后仍会接收事件，支持筛选事件、查看新增事件数和跟随最新消息
- Dashboard 新增[活动热力图](../ext/jt/jt808/dashboard/quick-start.md#配置项)，默认关闭。将 `jt808-server.features.dashboard.metrics-heatmap.enabled` 设为 `true` 后重启服务，当前实例开始在内存中累计历史数据
- Dashboard 新增快速导航和可配置的部署通知，支持简体中文、繁体中文（台湾、香港）和英文
- 新增独立压测服务 `loadtest/jt/jt-808-server-loadtest`，支持通过 TCP / UDP 测试注册、鉴权、心跳、位置上报和批量位置上报

### 🐞 Bug Fixes

#### 核心编解码

- 修复 Record 字段编码顺序与组件声明顺序不一致时构造参数错位，以及派生字段未匹配当前版本时构造参数缺失的问题
- 修复嵌套 POJO 的 `@EncodedLength` 回填错误、嵌套 Record 解码越过字段长度边界，以及运行时类型编解码丢失协议版本的问题
- 修复 `XtreamByteReader` 读取 ASCII 字符串时的类型转换异常，以及 `StringWrapperUtf8` 和 GB2312 字典键解码为错误类型的问题
- 修复 `U32` 字典键大于 `Integer.MAX_VALUE` 时编码抛出异常，以及 `Dict` 从 JSON 反序列化后丢失名称和扩展属性的问题
- 修复批量编码的 Trace 只记录部分结果，以及缓冲区起始索引非零时 Map 节点的字节范围和 HEX 显示错误的问题

#### 响应式服务端与 JT/T 协议

- 修复并发接入时会话重复创建、重复关闭及 TCP 连接断开后仍可能创建会话的问题。显式调用 `createSession()` 时，连接失效或创建中的会话被移除会收到 `SessionCreationRejectedException`
- 修复终端重连后仍向旧会话下发指令的问题。JT/T 808 在发送指令前登记应答等待项，避免终端快速应答时下发方一直等待
- 修复单个 UDP 数据报处理异常导致后续报文无法接收，以及断连、取消或封帧失败时 `ByteBuf` 泄漏或重复释放的问题
- 修复 JT/T 808 转义和分包未按可读区间处理、计算校验码改变读索引，以及自定义解密后消息体长度未更新的问题
- 修复 Disruptor 事件发布器在队列已满时关闭或在订阅回调中关闭时可能阻塞的问题
- 修复 Spring 容器关闭后 JT/T 808、JT/T 1078 仍占用端口和调度线程，以及 JT/T 808 未收齐的分包未释放的问题
- 修复 Dashboard 调试时错误合并不同组、缺失或重复的分包，以及事件订阅列表时间显示不正确的问题
- 修复[苏标附件上传](../ext/jt/jt808/extension/jiangsu.md)示例在分片缺失或晚到时未应答的问题。独立附件和带存储示例均会通过 `0x9212` 请求补传，支持重试 `0x1211`、`0x1212`，并清理过期的临时文件

### 🚀 Improvements

- Dashboard 在指标断流时标明最后采样时间，列表加载失败时支持重试，断开会话前增加目标确认
- [带存储示例](../ext/jt/jt808/quick-start/with-storage.md)共用一份 `compose.yaml`，可选择阻塞版或非阻塞版启动。附带 `demo.py`，无需真实终端即可验证心跳和报警附件上传
- 补充核心编解码、响应式服务端、JT/T 808 内置消息和 Dashboard 的回归测试
- 完善第三方源码、依赖和静态资源的许可声明，随构建产物分发相应许可文件

### 📔 Documentation

- 新增动态编解码[入门教程](../guide/core/dynamic/quick-start.md)、[DSL 配置参考](../guide/core/dynamic/dsl-reference.md)、[常用报文示例](../guide/core/dynamic/examples.md)和[错误排查指南](../guide/core/dynamic/troubleshooting.md)
- 新增 JT/T 808 [参数解析器](../ext/jt/jt808/customization/argument-resolver.md)和[自定义请求处理器](../ext/jt/jt808/customization/request-handler.md)文档

### 🔨 Dependency Updates

- Spring Boot BOM 升级至 `3.5.16`，Spring Cloud BOM 升级至 `2025.0.3`
- Gradle Wrapper 升级至 `9.9.4`，文档站和 Studio 前端构建使用 Node.js `>=26.0.0` 和 pnpm `12.30.1`

### ❤️ Contributors

- [OpenAI Codex](https://openai.com/codex/)
- [Claude](https://claude.ai/)
- [@hylexus](https://github.com/hylexus)

## 0.10.0 (2026-08-30)

### 🐞 Bug Fixes

- 修复 JT/T 808 2019 版 `0x0107` 查询终端属性应答中制造商 ID 字段长度错误的问题，由 11 字节修正为 5 字节 [#13](https://github.com/hylexus/xtream-codec/pull/13)

### 🚀 Improvements

- 补充 JT/T 808 2019 版及多版本合一 `0x0107` 消息的回归测试与 Dashboard 调试报文

### ❤️ Contributors

- [@yeluod](https://github.com/yeluod)
- [@hylexus](https://github.com/hylexus)

## 0.9.0 (2026-08-22)

### ⭐ New Features

- 新增结构化编解码跟踪能力，记录字段、集合、Map、长度字段等节点的编解码结果、字节范围和状态
- JT/T 808 调试面板新增编解码 Trace 查看、原始字节预览和结果详情展示

### 🚀 Improvements

- 重构 `CodecTracker`，统一编码和解码跟踪模型，并增强失败诊断与嵌套字段定位能力
- 调试面板支持更丰富的消息编辑、JSON 查看和 Trace 节点检查

### 🔨 Dependency Updates

- Gradle Wrapper 升级至 `9.7.1`

### ❤️ Contributors

- [OpenAI Codex](https://openai.com/codex/)
- [@hylexus](https://github.com/hylexus)

## 0.8.0 (2026-08-09)

### 📔 Documentation

- 更新自定义注解示例文档，改为直接引用后端源码，避免文档示例与实现分叉
- 补充 `@ReferencedByDocs` 关联，方便从源码快速定位对应文档页面

### ⭐ New Features

- 新增协议无关的通用 Server Builder，用于私有协议或未知协议场景
- 新增 JT/T 808 协议专用 Server Builder，覆盖指令/附件的 TCP 与 UDP 构建
- 新增 JT/T 1078 协议专用 Server Builder，覆盖音视频 TCP 与 UDP 构建

### 🐞 Bug Fixes

- 修复服务器启动监听器重复初始化时可能无法启动 Netty Server 的问题

### ❤️ Contributors

- [OpenAI Codex](https://openai.com/codex/)
- [@hylexus](https://github.com/hylexus)

## 0.7.0 (2026-08-08)

### 📔 Documentation

- 新增文档 [@EncodedLength](https://iotplanet.top/xtream-codec/guide/core/annotation-driven/encoded-length.html)

### ⭐ New Features

- 新增 [@EncodedLength](https://iotplanet.top/xtream-codec/guide/core/annotation-driven/encoded-length.html) 注解，支持编码时自动计算指定字段范围的实际编码字节数并回填到长度字段
- `@EncodedLength` 支持 `from` / `until` 声明左闭右开的字段范围；未指定边界时可从长度字段之后开始，或延伸到实体末尾
- `@EncodedLength` 支持 `u8`、`u16`、`u32` 无符号整数字段，并在元数据注册阶段校验非法引用、字段顺序、重复声明和不支持的长度字段格式

### 🚀 Improvements

- 编码器新增编码长度计划和运行时辅助逻辑；普通实体保持原有快速路径，带 `@EncodedLength` 的实体在编码阶段按实际写入字节数回填长度
- 更新 `DemoMessage005` 示例，演示 `@EncodedLength` 的典型协议体长度回填场景

### 🔨 Dependency Updates

- Gradle Wrapper 升级至 `9.7.0`
- 更新 Gradle Kotlin DSL 写法，替换已废弃或不推荐的 `settings` 委托、`tasks.registering` 和 `apply(plugin = "...")` 用法

### ❤️ Contributors

- [OpenAI Codex](https://openai.com/codex/)
- [@hylexus](https://github.com/hylexus)

## 0.6.0 (2026-06-02)

### 📔 Documentation

- 新增文档 [@DerivedField](https://iotplanet.top/xtream-codec/guide/core/annotation-driven/derived-field.html)
- 新增文档 [多版本支持](https://iotplanet.top/xtream-codec/guide/core/annotation-driven/multi-version.html)

### ⭐ New Features

- 新增 [@DerivedField](https://iotplanet.top/xtream-codec/guide/core/annotation-driven/derived-field.html) 注解

### ❤️ Contributors

- [opencode AI](https://github.com/anomalyco/opencode)
- [@hylexus](https://github.com/hylexus)

## 0.5.0 (2026-05-30)

### 📔 Documentation

- 新增 [服务端自定义注解示例](https://hylexus.github.io/xtream-codec/guide/server/samples/custom-demo-protocol/) 文档

### ⚠️ Breaking Changes

- `@XtreamMapField.PaddingType`
    - 删除 `io.github.hylexus.xtream.codec.core.annotation.map.XtreamMapField.PaddingType`
    - 使用 `io.github.hylexus.xtream.codec.core.annotation.PaddingType` 替代
- `XtreamMapField.KeyType`
    - 删除 `io.github.hylexus.xtream.codec.core.annotation.map.XtreamMapField.KeyType`
    - 使用 `io.github.hylexus.xtream.codec.core.annotation.ext.KeyType` 替代
- `XtreamMapField.ValueLengthType`
    - 删除 `io.github.hylexus.xtream.codec.core.annotation.map.XtreamMapField.ValueLengthType`
    - 使用 `io.github.hylexus.xtream.codec.core.annotation.ext.LengthFieldType` 替代
- `XtreamMapField.Key`
    - 删除 `io.github.hylexus.xtream.codec.core.annotation.map.XtreamMapField.Key`
    - 使用 `io.github.hylexus.xtream.codec.core.annotation.ext.Key` 替代
- `XtreamMapField.ValueLength`
    - 删除 `io.github.hylexus.xtream.codec.core.annotation.map.XtreamMapField.ValueLength`
    - 使用 `io.github.hylexus.xtream.codec.core.annotation.ext.ValueLength` 替代
- `XtreamMapField.FallbackValueMatcher`
    - 删除 `io.github.hylexus.xtream.codec.core.annotation.map.XtreamMapField.FallbackValueMatcher`
    - 使用 `io.github.hylexus.xtream.codec.core.annotation.ext.FallbackValueMatcher` 代替
- `XtreamMapField.ValueMatcher`
    - 删除 `io.github.hylexus.xtream.codec.core.annotation.map.XtreamMapField.ValueMatcher`
    - 使用 `io.github.hylexus.xtream.codec.core.annotation.ext.ValueMatcher` 代替
- `XtreamMapField.DecoderParam`
    - 删除 `io.github.hylexus.xtream.codec.core.annotation.map.XtreamMapField.DecoderParam`
    - 使用 `io.github.hylexus.xtream.codec.core.annotation.ext.ValueDecoderCommonParam` 代替

### ⭐ New Features

- 新增内置编解码器 `StringFieldCodecAscII`

## 0.5.0-rc.3 (2026-05-27)

### ⭐ New Features

- 重构 `AbstractMapFieldCodec`

## 0.5.0-rc.2 (2026-05-22)

### 🎯 Highlights

`jt-808-server-dashboard-ui` 重构。感谢 [@dfEric](https://github.com/dfEric) 的贡献。

### ⭐ New Features

- [可观测性 #7](https://github.com/hylexus/xtream-codec/issues/7)
- [核心代码去掉 Lombok #12](https://github.com/hylexus/xtream-codec/issues/12)

### ❤️ Contributors

- [@dfEric](https://github.com/dfEric)
- [@hylexus](https://github.com/hylexus)

## 0.5.0-rc.1 (2026-01-11)

### ⭐ New Features

- 兼容低版本 `spring-boot` [#11](https://github.com/hylexus/xtream-codec/issues/11)

## 0.4.0 (2026-01-03)

### ⭐ New Features

- 多表达式引擎支持 [#5](https://github.com/hylexus/xtream-codec/issues/5)
- 数据类型扩展 [#6](https://github.com/hylexus/xtream-codec/issues/6)
    - `io.github.hylexus.xtream.codec.core.type.TLV`
    - `io.github.hylexus.xtream.codec.core.type.Pair`
    - `io.github.hylexus.xtream.codec.core.type.simple.DataField`
- 可观测性 - 后端 [#8](https://github.com/hylexus/xtream-codec/issues/8)

## 0.3.0 (2025-10-26)

### 🎯 Highlights

- 默认属性访问策略由 `反射` 改为 `java.lang.invoke.LambdaMetafactory`

### ⭐ New Features

- 新增 `@XtreamEntity` 注解，支持配置类级别的属性访问策略
- 新增 `@XtreamField.propertyAccessStrategy()` 属性，支持配置字段级别的属性访问策略

### 🐞 Bug Fixes

- 修复 `AbstractJt808Message` 初始化异常

### 🔨 Dependency Updates

- 可空性标记全部使用 [jspecify](https://jspecify.dev/)
- 彻底移除 `jakarta.annotation-api`

## 0.2.0 (2025-10-18)

### ⭐ New Features

- 增强 `Record` 类型的表达式解析功能
- 增强 `Record` 类型的 `CodecTracker` 埋点
- 重构 `BeanPropertyMetadata.PropertyGetter` 和 `BeanPropertyMetadata.PropertySetter` 的实现类
