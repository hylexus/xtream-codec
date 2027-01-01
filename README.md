<h1 align="center">
  <img src="assets/branding/readme-banner.svg" alt="xtream-codec" width="100%">
</h1>

<p align="center"><strong>面向二进制协议的 Java 编解码与网络通信框架</strong></p>

<p align="center">
    <a href="https://www.apache.org/licenses/LICENSE-2.0">
        <img alt="license" src="https://img.shields.io/badge/License-Apache2-blue" />
    </a>
    <a href="https://openjdk.org/projects/jdk/21">
        <img alt="JDK" src="https://img.shields.io/badge/JDK-21-red" />
    </a>
    <a href="https://central.sonatype.com/namespace/io.github.hylexus.xtream">
        <img alt="Maven Central" src="https://img.shields.io/maven-central/v/io.github.hylexus.xtream/xtream-codec-core.svg?label=Maven%20Central&color=green-light" />
    </a>
    <a href="https://github.com/hylexus/xtream-codec/actions/workflows/gradle-build-linux-platform.yml">
        <img alt="Gradle Build" src="https://img.shields.io/github/actions/workflow/status/hylexus/xtream-codec/gradle-build-linux-platform.yml?logo=gradle&label=Gradle%20Build">
    </a>
</p>

<p align="center">
  <a href="https://iotplanet.top/xtream-codec/">国内文档</a> ·
  <a href="https://hylexus.github.io/xtream-codec/">GitHub Pages</a> ·
  <a href="#快速开始">快速开始</a> ·
  <a href="#codec-studio">Codec&nbsp;Studio</a> ·
  <a href="#jtt-808">JT/T&nbsp;808</a> ·
  <a href="docs/src/release-notes/latest.md">更新日志</a> ·
  <a href="https://deepwiki.com/hylexus/xtream-codec/">DeepWiki（AI）</a>
</p>

**xtream-codec** 可以按 Java 注解将字节解码成对象，也能在运行时加载 JSON 协议定义。通过 **Codec Studio**，你可以在浏览器里逐位检查报文。
只做编解码时，单独引入 **Core** 即可。需要接入设备时，可以搭建自己的异步非阻塞 TCP/UDP 服务端，或直接使用 **JT/T 808** 扩展。

> **免费开源** · 遵守适用许可证即可使用、修改、再分发及商用。[免责声明与第三方商业化 / Disclaimer](docs/src/disclaimer.md)
>
> You may use, modify, redistribute and use xtream-codec commercially under the applicable licenses.

## 快速开始

| 我想做什么                             | 从哪里开始                                                                                                     |
|----------------------------------------|----------------------------------------------------------------------------------------------------------------|
| 在 Java 中解析自定义报文               | [用注解定义字段](#注解驱动) · [Maven 与 Gradle 配置](docs/src/guide/core/quick-start/quick-start.md)           |
| 在运行时加载协议定义                   | [动态 DSL](#动态-dsl) · [Java API](docs/src/guide/core/dynamic/README.md)                                      |
| 粘贴 HEX，找出某个字段占用了哪些位     | [启动 Codec Studio](#codec-studio)，无需连接设备                                                               |
| 开发自己的 TCP/UDP 服务端              | [请求处理示例](#tcpudp-服务端) · [完整工程](quick-start/custom-annotation-server)                              |
| 接入 JT/T 808 终端，查看会话或下发指令 | [体验 Dashboard](#jtt-808) · [集成 Spring Boot Starter](docs/src/ext/jt/jt808/quick-start/quick-start.md)      |
| 保存 JT/T 808 报文和附件               | [用 Docker Compose 启动 MySQL 和 RustFS 示例](quick-start/jt/jt-808-server-quick-start-with-storage/README.md) |
| 试用 JT/T 1078 音视频服务              | [查看开发进度与示例](ext/jt/jt-1078-server-spring-boot-starter-reactive/README.md)                             |

## 二进制编解码

假设设备发来一条 9 字节的报文 `B1 07 02 01 12 34 02 56 78`。首字节包含两个位字段，负载中有两条数据，每条由一个编号和一个大端无符号整数构成。

| 原始字节   | 字段                       | 解码结果                    |
|------------|----------------------------|-----------------------------|
| `B1`       | 高 3 位版本号，低 5 位标志 | `101` → 5，`10001` → 17     |
| `07`       | 负载长度                   | 7 字节，包含数量字段        |
| `02`       | 数据条数                   | 2                           |
| `01 12 34` | 第一条数据                 | `code = 1`，`value = 4660`  |
| `02 56 78` | 第二条数据                 | `code = 2`，`value = 22136` |

### 注解驱动

对于结构固定的协议，可以在 Java Record 或 POJO 上标注字段类型。在 JDK 21 工程中引入 [Core 依赖](docs/src/guide/core/quick-start/quick-start.md#引入依赖)，编译并运行下面的类，试着把第一条数据 `01 12 34` 解码后再编码。

```kotlin
implementation("io.github.hylexus.xtream:xtream-codec-core:0.11.0")
```

```java
import io.github.hylexus.xtream.codec.core.EntityCodec;
import io.github.hylexus.xtream.codec.core.type.Preset;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;

public class CodecDemo {
    public record Item(@Preset.RustStyle.u8 short code, @Preset.RustStyle.u16 int value) {
    }

    public static void main(String[] args) {
        final var codec = EntityCodec.DEFAULT;
        final var buffer = Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump("011234"));
        try {
            final Item item = codec.decode(Item.class, buffer);
            System.out.println(item);                        // Item[code=1, value=4660]
            codec.encode(item, buffer.clear());
            System.out.println(ByteBufUtil.hexDump(buffer)); // 011234
        } finally {
            buffer.release();
        }
    }
}
```

[字段类型](docs/src/guide/core/annotation-driven/data-types.md) · [长度回填](docs/src/guide/core/annotation-driven/encoded-length.md) · [多版本协议](docs/src/guide/core/annotation-driven/multi-version.md) · [编解码跟踪](docs/src/guide/core/annotation-driven/entity-codec-tracker.md)

### 动态 DSL

如果协议结构需要在运行时加载，可以用 JSON 或 Java API 定义字段。下面的 JSON 可以直接导入 Studio，解析报文的第一个字节 `B1`。

```json
{
  "schemaVersion": 1,
  "fields": [
    {
      "id": "version",
      "type": "u3"
    },
    {
      "id": "flags",
      "type": "u5"
    }
  ]
}
```

解码得到 `{"version": 5, "flags": 17}`。要处理完整的 9 字节，导入[完整协议定义](xtream-codec-core/src/test/resources/dynamic/docs/quick-start.json)，或在 Studio 中选择「位字段与嵌套集合」。编码时，编解码器会根据负载大小自动回填 `length`。

<details>
<summary>查看完整报文的解码结果</summary>

```json
{
  "version": 5,
  "flags": 17,
  "length": 7,
  "payload": {
    "count": 2,
    "items": [
      {
        "code": 1,
        "value": 4660
      },
      {
        "code": 2,
        "value": 22136
      }
    ]
  }
}
```

</details>

[从协议表写出第一份 DSL](docs/src/guide/core/dynamic/quick-start.md) · [常用报文示例](docs/src/guide/core/dynamic/examples.md) · [DSL 配置参考](docs/src/guide/core/dynamic/dsl-reference.md)

## Codec Studio

Studio 是独立运行的通用报文工作区。你可以可视化编辑字段、修改 DSL、保存多份报文，并通过 Trace 在字段树和原始 HEX 之间双向定位。

[![Studio 高亮显示第一条数据的 value 对应的字节 12 34](docs/src/.vuepress/public/img/readme/studio-field-trace.png)](docs/src/.vuepress/public/img/readme/studio-field-trace.png)

```shell
docker run -it --rm \
  -p 127.0.0.1:8765:8765 \
  -v xtream-codec-studio-data:/data \
  registry.cn-hangzhou.aliyuncs.com/xtream-codec/xtream-codec-studio-app:latest
```

1. 打开 [Studio](http://127.0.0.1:8765)，在「示例」中选择「位字段与嵌套集合」。
2. 在「解码字节」中粘贴 `b10702011234025678`，点击「解码为字段值」。
3. 在「HEX 与字段跟踪」中选中 `payload.items[0].value`，对应的字节是 `12 34`，十进制值为 `4660`。

保存到服务器的报文位于 Docker 命名卷 `xtream-codec-studio-data`，删除容器后仍会保留。也可以用 Java 21 运行[单文件 JAR](docs/src/guide/core/dynamic/studio.md)。

<details>
<summary>更多截图 · 可视化编辑、DSL JSON 和 JT/T 808 位字段</summary>

| 可视化编辑嵌套数组 | 用 DSL JSON 定义同一份报文 |
| --- | --- |
| [![编辑数组元素并查看编码值](docs/src/.vuepress/public/img/readme/studio-visual-editor.png)](docs/src/.vuepress/public/img/readme/studio-visual-editor.png) | [![定义位宽和负载长度回填规则](docs/src/.vuepress/public/img/readme/studio-dsl.png)](docs/src/.vuepress/public/img/readme/studio-dsl.png) |

在内置的「808 · 0200 位置汇报」示例中，选中 `bodyLength`，可以看到消息体长度在两个字节中占用的 10 个 bit。与终端联调时，请使用下方的 [JT/T 808 Dashboard](#jtt-808)。

[![Studio 高亮显示消息体长度占用的 10 个 bit](docs/src/.vuepress/public/img/readme/studio-808-body-length.png)](docs/src/.vuepress/public/img/readme/studio-808-body-length.png)

</details>

## TCP/UDP 服务端

`xtream-codec-server-reactive` 基于 Reactor Netty 管理连接和会话，支持按协议自定义请求路由、过滤器和异常处理。可以直接从[自定义协议服务端示例](quick-start/custom-annotation-server/README.md)开始，无需 Spring Boot。

示例工程用自定义注解 `@DemoMessageMapping` 将消息类型 `0x12` 路由到温湿度处理器。框架解码出 `TemperatureReport`，再把处理器返回的应答编码发回设备。

```java
@DemoMessageMapping(msgType = {0x12})
@XtreamResponseBody
public Mono<GenericAckResponse> handleTemperatureReport(@XtreamRequestBody TemperatureReport report) {
    log.info("Received temperature report: {}°C, {}%RH",
            report.temperatureInCelsius(), report.humidityInPercent());
    return Mono.just(new GenericAckResponse(0x12, 0));
}
```

[协议格式](docs/src/guide/server/samples/custom-demo-protocol/protocol.md) · [自定义注解与处理器](docs/src/guide/server/samples/custom-demo-protocol/handler-demo.md) · [请求分发机制](docs/src/guide/server/request-processing/dispatcher-handler.md)

## JT/T 808

[JT/T 808 Starter](ext/jt/jt-808-server-spring-boot-starter-reactive) 支持 2013 和 2019 版协议、分包、加解密、指令下发、苏标附件服务和链路数据订阅。 **Dashboard** 随服务端运行，可查看在线会话、跟踪终端收发链路和调试已注册的报文。

[![JT/T 808 仪表盘的通道指标、实时趋势和近 7 天活动热力图](docs/src/.vuepress/public/img/ext/jt/jt808/dashboard/overview-dashboard.png)](docs/src/.vuepress/public/img/ext/jt/jt808/dashboard/overview-dashboard.png)

截图使用本机模拟终端和自定义端口。[活动热力图](docs/src/ext/jt/jt808/dashboard/quick-start.md#配置项)默认关闭，图中的历史数据为模拟数据。

<details>
<summary>更多截图 · 指令会话、链路监控和编解码调试</summary>

**指令会话**支持按终端号、协议版本或传输协议筛选在线终端。

[![按版本和 TCP 或 UDP 筛选指令会话](docs/src/.vuepress/public/img/ext/jt/jt808/dashboard/overview-session.png)](docs/src/.vuepress/public/img/ext/jt/jt808/dashboard/overview-session.png)

打开某个终端的**链路监控**，可以对照心跳、位置上报和服务端应答的原始报文。

[![在同一会话中查看终端请求和服务端响应](docs/src/.vuepress/public/img/ext/jt/jt808/dashboard/overview-data-link.png)](docs/src/.vuepress/public/img/ext/jt/jt808/dashboard/overview-data-link.png)

在**编解码调试**中解码 `0x0200` 位置汇报，选中 `body.latitude` 查看纬度的字节范围和字段值。

[![查看位置汇报中纬度字段的解码详情](docs/src/.vuepress/public/img/ext/jt/jt808/dashboard/codec-debug.png)](docs/src/.vuepress/public/img/ext/jt/jt808/dashboard/codec-debug.png)

</details>

### 本地体验 Dashboard

```shell
docker run -it --rm \
  -p 127.0.0.1:8888:8888 \
  registry.cn-hangzhou.aliyuncs.com/xtream-codec/jt-808-server-quick-start-with-dashboard:latest
```

打开 [Dashboard](http://127.0.0.1:8888/dashboard-ui/)。这条命令只向本机开放管理页面。上面的 Studio 和 Dashboard 镜像均支持 amd64 和 arm64。

### 接入终端

启动容器时，根据终端使用的协议，在镜像名前添加 `-p 3927:3927/tcp` 或 `-p 3721:3721/udp`。将终端的服务器地址设为可达的宿主机 IP，端口使用对应的 `3927` 或 `3721`。终端连接后，在 Dashboard 的会话列表中查看连接状态。

| 使用场景                                  | 示例与文档                                                                                                                                                                                                |
|-------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 接入现有 Spring Boot 项目                 | [Starter 配置](docs/src/ext/jt/jt808/quick-start/quick-start.md) · [Maven 示例](https://github.com/iotplanet/jt-808-quick-start) · [自定义处理器](docs/src/ext/jt/jt808/customization/request-handler.md) |
| 配置管理页面                              | [Dashboard 配置与监控](docs/src/ext/jt/jt808/dashboard/quick-start.md)                                                                                                                                    |
| 在 MySQL 中保存报文，在 RustFS 中保存附件 | [Compose 配置](quick-start/jt/jt-808-server-quick-start-with-storage/compose.yaml) · [启动与验证](quick-start/jt/jt-808-server-quick-start-with-storage/README.md)                                        |
| 集成存储逻辑                              | [WebFlux 非阻塞版](quick-start/jt/jt-808-server-quick-start-with-storage-nonblocking/README.md) · [Spring MVC 阻塞版](quick-start/jt/jt-808-server-quick-start-with-storage-blocking/README.md)           |

## JT/T 1078

音视频扩展仍在开发中，暂未纳入 Maven Central 发布范围。仓库提供 [WebFlux 示例](quick-start/jt/jt-1078-server-quick-start-nonblocking/docker/jt-1078-server-quick-start-nonblocking)和 [Servlet 示例](quick-start/jt/jt-1078-server-quick-start-blocking/docker/jt-1078-server-quick-start-blocking)
。支持情况和参考实现见[扩展说明](ext/jt/jt-1078-server-spring-boot-starter-reactive/README.md)。

## 文档与示例

| 主题       | 阅读入口                                                                                                                                                                                                                                      |
|------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 协议实战   | [自定义二进制协议](docs/src/guide/core/samples/custom-protocol-sample-01/protocol.md) · [JT/T 808 报文](docs/src/guide/core/samples/custom-protocol-sample-02/protocol.md)                                                                    |
| 动态编解码 | [Java 集成](docs/src/guide/core/dynamic/README.md) · [可运行测试](xtream-codec-core/src/test/java/io/github/hylexus/xtream/codec/core/dynamic/engine/DynamicQuickStartTest.java) · [错误排查](docs/src/guide/core/dynamic/troubleshooting.md) |
| 源码与调试 | [快速启动工程](quick-start) · [调试示例](debug) · [常见问题](docs/src/frequently-asked-questions/README.md)                                                                                                                                   |

## 版本与兼容性

`0.11.0` 使用 **JDK 21**，构建时采用 Spring Boot `3.5.16` 和 Spring Cloud `2025.0.3` 的 BOM。版本配置见 [gradle.properties](gradle.properties)。升级前请查看[版本变更与迁移说明](docs/src/release-notes/latest.md)。

<details>
<summary>历史版本的 Spring 兼容性</summary>

| xtream-codec | Spring Boot | Spring Cloud |
|--------------|-------------|--------------|
| **0.1.x**    | **3.5.6+**  | **2025.0.0** |
| **0.0.x**    | **3.2.x+**  | **2023.0.3** |

</details>

## 项目架构与开发

下图按使用路径展示主要模块。Core 可独立集成，Studio 直接使用 Core 的动态编解码能力。自定义服务端和 JT/T 扩展共用响应式服务端。

![Base 支撑 Core，Core 提供注解与动态编解码，供 Studio 和 Server 使用。Server 支撑自定义协议、JT/T 808 和 JT/T 1078，Dashboard 依赖 JT/T 808。](assets/branding/modules.svg)

<details>
<summary>Maven Central 发布模块及用途</summary>

以下构件共用 Group ID `io.github.hylexus.xtream`。

| Artifact ID                                                                                                         | 用途                       |
|---------------------------------------------------------------------------------------------------------------------|----------------------------|
| [xtream-codec-dependencies](xtream-codec-dependencies)                                                              | BOM，统一管理依赖版本      |
| [xtream-codec-base](xtream-codec-base)                                                                              | 公共基础类型、表达式和工具 |
| [xtream-codec-core](xtream-codec-core)                                                                              | 注解与动态编解码           |
| [xtream-codec-server-reactive](xtream-codec-server-reactive)                                                        | TCP/UDP 服务端             |
| [jt-808-server-spring-boot-starter-reactive](ext/jt/jt-808-server-spring-boot-starter-reactive)                     | JT/T 808 服务端集成        |
| [jt-808-server-dashboard-spring-boot-starter-reactive](ext/jt/jt-808-server-dashboard-spring-boot-starter-reactive) | JT/T 808 管理与调试        |

[Studio 应用](xtream-codec-studio-app)和 [Studio 前端](xtream-codec-studio-ui)组成独立的报文工作区。

</details>

<details>
<summary>服务端设计与 Spring WebFlux 组件对照</summary>

[服务端核心](xtream-codec-server-reactive)最初借鉴 Spring MVC，随后采用 Spring WebFlux 的请求处理流程和响应式编排。部分基础类型从 Spring 移植，针对 TCP/UDP 做了调整。

Reactor Netty 和 xtream-codec 的服务端组件负责 TCP/UDP 连接及数据收发。集成 Spring 时，容器负责发现、装配和配置扩展组件。

| Spring WebFlux                 | xtream-codec                         | 职责                               |
|--------------------------------|--------------------------------------|------------------------------------|
| `ServerWebExchange`            | `XtreamExchange`                     | 聚合请求、响应、会话和请求级上下文 |
| `WebFilter` / `WebFilterChain` | `XtreamFilter` / `XtreamFilterChain` | 组成请求过滤器链                   |
| `DispatcherHandler`            | `DispatcherXtreamHandler`            | 编排请求分发流程                   |
| `HandlerMapping`               | `XtreamHandlerMapping`               | 根据协议请求找到处理器对象         |
| `HandlerAdapter`               | `XtreamHandlerAdapter`               | 识别并执行不同类型的处理器         |
| `HandlerResultHandler`         | `XtreamHandlerResultHandler`         | 处理业务返回值并写出协议响应       |
| `WebExceptionHandler`          | `XtreamRequestExceptionHandler`      | 统一处理请求链路中的异常           |

```text
请求解码 → FilterChain → HandlerMapping → HandlerAdapter → HandlerResultHandler → 响应编码与写出
```

`XtreamHandlerMapping` 以 `Object` 返回处理器，分发器选择能执行该对象的 `XtreamHandlerAdapter`。注解处理器、`SimpleXtreamRequestHandler` 和自定义处理器对象因此可以共用同一条分发链路。

</details>

### 参与开发

使用 JDK 21 和仓库自带的 Gradle Wrapper，在根目录执行 `./gradlew :xtream-codec-core:test` 运行核心测试，或执行 `./gradlew build` 构建项目。详见[源码构建指南](docs/src/frequently-asked-questions/building-from-source.md)。

欢迎在 [Issues](https://github.com/hylexus/xtream-codec/issues) 提交可复现的报文、协议定义和预期结果。请先移除设备标识等敏感信息。版本计划见 [Milestones](https://github.com/hylexus/xtream-codec/milestones)。

当前改进方向包括增强 Core 注解、简化服务端初始化、统一 JT/T 808 术语和完善 Dashboard。音视频相关任务见 [JT/T 1078 开发进度](ext/jt/jt-1078-server-spring-boot-starter-reactive/README.md#开发进度)。

## ProjectNaming / 项目命名

项目名来源: `xtream-codec == xtream + codec`

- `xtream == Extensible + Stream`(发音特点合成)
    - `Extensible`: 可扩展
    - `Stream`: <span style="color:red;font-weight:bold;">非阻塞</span>
      的流式编程 ([projectreactor](https://projectreactor.io))
- `codec == Coder + Decoder`

## 开源协议与第三方声明

项目代码采用 [Apache License 2.0](LICENSE)，文件或目录另有声明的除外。第三方源码、依赖及模板适用各自的许可条款。再分发时请保留相应的许可和归属材料，包括前端生产构建生成的 `THIRD-PARTY-FRONTEND-NOTICES.txt`。

[NOTICE](NOTICE) · [第三方源码归属](THIRD-PARTY-SOURCE-NOTICES.txt) · [第三方许可材料与分发说明](THIRD-PARTY-MATERIALS.md) · [免责声明与第三方商业化](docs/src/disclaimer.md)

## 致谢

感谢各上游项目的作者和贡献者。JT/T 1078 的音视频资料、参考实现与相关作者见[扩展说明](ext/jt/jt-1078-server-spring-boot-starter-reactive/README.md#音视频资料和参考实现)。

<details>
<summary>开发工具与辅助说明</summary>

- [OpenCode](https://github.com/anomalyco/opencode)
- [andrej-karpathy-skills](https://github.com/forrestchang/andrej-karpathy-skills)
- [OpenSpec](https://github.com/Fission-AI/OpenSpec)
- [oh-my-openagent](https://github.com/code-yeongyu/oh-my-openagent)

部分代码和资源在 AI 辅助下完成，相关记录见源码或[静态资源说明](assets/STATIC-ASSETS.md)。

</details>

## 支持项目

如果项目对你有帮助，欢迎分享使用经验，或请作者喝一杯 🍺

<details>
<summary>查看打赏二维码</summary>

![打赏二维码](docs/src/.vuepress/public/img/pay.png)

</details>
