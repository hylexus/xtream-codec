---
article: false
icon: file
tag:
  - JT/T 808
---

# 苏标

## 介绍

`jt-808-server-spring-boot-starter-reactive` 中已经内置了对苏标的支持。

## 附件上传时序

终端完成 JT/T 808 鉴权后，通过带报警附加项的位置上报触发附件上传。图中按顺序展示定位应答 `0x8001` 和附件上传指令 `0x9208`，带存储示例中两者独立发送，实际接收顺序可能不同。

![苏标附件上传时序图](/img/ext/jt/jt808/extension/su-biao-attachment-flow.svg)

`0x9212` 的结果为 `0x00` 时，终端可以继续上传下一份附件。结果为 `0x01` 时，终端按应答中的偏移量和长度补传文件片段。下方示例在文件完整保存后回复 `0x00`；分片不全时回复 `0x01` 并列出缺失区间，终端补传后再次发送 `0x1212`；写入失败或声明大小与登记不一致时跳过应答，终端超时后可重发 `0x1212`。

::: details Mermaid 源码

```mermaid
---
config:
    theme: neutral
    fontFamily: system-ui, sans-serif
    sequence:
        mirrorActors: false
---
sequenceDiagram
    %% 将此代码块的内容保存为 attachment-flow.mmd，然后在仓库根目录运行下方命令。
    %% npx --yes --package @mermaid-js/mermaid-cli@11.12.0 mmdc -i attachment-flow.mmd -o docs/src/.vuepress/public/img/ext/jt/jt808/extension/su-biao-attachment-flow.svg -b white
    accTitle: 苏标附件上传时序
    accDescr: 终端上报报警后，指令服务器下发附件上传指令。终端向附件服务器逐个上传文件，按上传结果继续上传或补传指定片段。
    participant T as 终端
    participant I as 指令服务器
    participant A as 附件服务器

    T->>I: 0x0200 位置上报（含报警附加项）
    I-->>T: 0x8001 平台通用应答
    I->>T: 0x9208 下发附件服务器地址、端口及报警标识
    T-->>I: 0x0001 终端通用应答
    Note over T,A: 终端按指令中的地址和端口接入附件服务器
    T->>A: 0x1210 上报报警附件列表
    A-->>T: 0x8001 平台通用应答

    loop 逐个上传附件
        T->>A: 0x1211 上报文件信息
        A-->>T: 0x8001 平台通用应答
        T->>A: 0x30316364 分片发送文件数据
        T->>A: 0x1212 通知文件上传完成
        A-->>T: 0x9212 返回结果（0x00 完成／0x01 补传）
        loop 收到 0x01 时
            T->>A: 0x30316364 补传指定偏移量和长度的数据
            T->>A: 0x1212 再次通知文件上传完成
            A-->>T: 0x9212 返回上传结果
        end
    end
```

:::

## 启用附件服务

```yaml
jt808-server:
  ## ... 省略其他配置 ...
  ## 附件服务器
  attachment-server:
    # TCP 服务配置(附件服务器)
    tcp-server:
      enabled: true
      host: 0.0.0.0
      port: 3824
      ## 指令报文的最大长度
      ## @see: io.netty.handler.codec.DelimiterBasedFrameDecoder.maxFrameLength
      max-instruction-frame-length: 1024
      ## 苏标扩展码流消息 0x30316364 的最大长度(66560 = 1024 * 65)
      ## @see io.netty.handler.codec.DelimiterBasedFrameDecoder.maxFrameLength
      max-stream-frame-length: 66560
      ## 附件务器的会话空闲状态检查器(TCP)
      session-idle-state-checker:
        reader-idle-time: 0s
        writer-idle-time: 0s
        all-idle-time: 10m
      ## 请求处理线程
      loop-resources:
        select-count: 1
        worker-count: 10
        thread-name-prefix: xtream-tcp
        daemon: true
        colocate: true
        prefer-native: true
    # UDP 服务配置(附件服务器)
    udp-server:
      enabled: true
      # 绑定所有网卡
      host: 0.0.0.0
      # UDP 服务端口
      port: 3618
      ## 附件服务器的会话空闲状态检查器(UDP)
      session-idle-state-checker:
        max-idle-time: 10m
        check-interval: 10s
        check-backoff-time: 10s
      ## 请求处理线程
      loop-resources:
        select-count: 1
        worker-count: 10
        thread-name-prefix: xtream-udp
        daemon: true
        colocate: true
        prefer-native: true
```

## 附件消息处理示例

苏标扩展码流 `0x30316364` 可通过 `@Jt808RequestHandlerMapping` 处理。两版独立附件示例都在服务层用 `Cache<Key, Upload>` 按终端号和文件名跟踪上传。

| 报文 | 服务方法 | 处理 |
| --- | --- | --- |
| `0x1210` | `register` | 登记附件清单，每个文件单独计时 |
| `0x1211` | `start` | 核对声明大小，创建本地 `.part` 文件 |
| `0x30316364` | `write` | 按偏移写入，记录已成功写入的范围 |
| `0x1212` | `finish` | 确认分片完整后保留本地成品，移除上传状态 |

非阻塞版把本地文件操作交给 `boundedElastic`，同一文件按顺序执行这些操作。可以在 `demo-app.attachment-server.temporary-path` 对应目录查看文件，并从完成日志找到原文件名与成品路径。

两版示例源码可以从 GitHub 或 Gitee 浏览。

| 版本 | GitHub | Gitee |
| --- | --- | --- |
| 阻塞版 | [完整示例](https://github.com/hylexus/xtream-codec/tree/main/quick-start/jt/jt-808-attachment-server-quick-start-blocking) · [处理器](https://github.com/hylexus/xtream-codec/blob/main/quick-start/jt/jt-808-attachment-server-quick-start-blocking/src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/attachment/blocking/handler/AttachmentFileHandlerBlocking.java) · [文件服务](https://github.com/hylexus/xtream-codec/blob/main/quick-start/jt/jt-808-attachment-server-quick-start-blocking/src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/attachment/blocking/service/AttachmentFileServiceBlocking.java) | [完整示例](https://gitee.com/hylexus/xtream-codec/tree/main/quick-start/jt/jt-808-attachment-server-quick-start-blocking) · [处理器](https://gitee.com/hylexus/xtream-codec/blob/main/quick-start/jt/jt-808-attachment-server-quick-start-blocking/src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/attachment/blocking/handler/AttachmentFileHandlerBlocking.java) · [文件服务](https://gitee.com/hylexus/xtream-codec/blob/main/quick-start/jt/jt-808-attachment-server-quick-start-blocking/src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/attachment/blocking/service/AttachmentFileServiceBlocking.java) |
| 非阻塞版 | [完整示例](https://github.com/hylexus/xtream-codec/tree/main/quick-start/jt/jt-808-attachment-server-quick-start-nonblocking) · [处理器](https://github.com/hylexus/xtream-codec/blob/main/quick-start/jt/jt-808-attachment-server-quick-start-nonblocking/src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/attachment/nonblocking/handler/AttachmentFileHandlerNonBlocking.java) · [文件服务](https://github.com/hylexus/xtream-codec/blob/main/quick-start/jt/jt-808-attachment-server-quick-start-nonblocking/src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/attachment/nonblocking/service/AttachmentFileServiceNonblocking.java) | [完整示例](https://gitee.com/hylexus/xtream-codec/tree/main/quick-start/jt/jt-808-attachment-server-quick-start-nonblocking) · [处理器](https://gitee.com/hylexus/xtream-codec/blob/main/quick-start/jt/jt-808-attachment-server-quick-start-nonblocking/src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/attachment/nonblocking/handler/AttachmentFileHandlerNonBlocking.java) · [文件服务](https://gitee.com/hylexus/xtream-codec/blob/main/quick-start/jt/jt-808-attachment-server-quick-start-nonblocking/src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/attachment/nonblocking/service/AttachmentFileServiceNonblocking.java) |

下面是非阻塞版处理器。

@[code java](@project/quick-start/jt/jt-808-attachment-server-quick-start-nonblocking/src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/attachment/nonblocking/handler/AttachmentFileHandlerNonBlocking.java)
