## Why

链路监控当前在模态抽屉中运行。用户等待报文期间无法继续操作控制台，收起界面还会断开订阅。

## What Changes

- 将单终端链路监控提升到控制台公共布局，提供可收起的监控面板和独立的停止操作。
- 将页头铃铛接入监控状态、新事件数和面板开关。
- 支持本地保留条数、事件过滤和按需跟随最新事件。

## Capabilities

### New Capabilities

- `jt808-dashboard-link-monitor`：定义单终端链路监控的生命周期、入口和事件查看交互。

### Modified Capabilities
无。

## Impact

涉及控制台公共布局、页头和两张会话列表。复用 `event/link-data` SSE 接口。
