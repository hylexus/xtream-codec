---
icon: info-circle
article: false
---

# 介绍

::: tip

如果你不需要该组件，可以跳过本节。

:::

## 作用

JT/T 808 Dashboard 随服务端运行。你可以查看各通道的运行状态，跟踪单个终端的收发报文，也可以使用服务端已注册的编解码器调试报文。

## 效果图

以下截图使用本机模拟终端。演示环境使用了自定义端口，默认端口和启动方式见[快速开始](./quick-start.md)。

### 仪表盘

查看 TCP 和 UDP 指令通道的在线会话数、累计请求数，以及会话和线程数量的变化趋势。

![仪表盘中的通道指标、实时趋势、请求数和在线会话峰值热力图](/img/ext/jt/jt808/dashboard/overview-dashboard.png)

活动热力图按小时展示近 7 天的请求数和在线会话峰值，默认关闭。将 [`jt808-server.features.dashboard.metrics-heatmap.enabled`](./quick-start.md#配置项) 设为 `true` 并重启服务后，当前实例开始累积数据。图中使用了模拟历史数据，刚启动的实例会用斜纹标记尚无数据的时段。

### 指令会话

按终端号或会话 ID 搜索，也可以按协议版本和传输协议筛选。通过“最后通信”查看终端最近一次与服务端交互的时间。

![2013 和 2019 版终端的 TCP 与 UDP 会话](/img/ext/jt/jt808/dashboard/overview-session.png)

### 链路监控

在会话列表的“操作”列点击“链路监控”。侧栏按时间展示终端请求与服务端应答，图中可以看到心跳（`0x0002`）和位置上报（`0x0200`）的收发记录。

![同一终端的心跳、位置上报和服务端应答](/img/ext/jt/jt808/dashboard/overview-data-link.png)

### 编解码调试

选择“解码”和位置汇报实体 `BuiltinMessage0200`，填入报文 HEX 后点击“解码”。在 Trace 树中选中 `body.latitude`，右侧显示纬度字段占用的 4 个字节、解码值和处理器。

![位置汇报报文的解码结果和纬度字段详情](/img/ext/jt/jt808/dashboard/codec-debug.png)


