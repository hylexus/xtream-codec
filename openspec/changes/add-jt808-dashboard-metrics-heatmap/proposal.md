## Why

JT/T 808 Dashboard 的实时趋势适合查看近期变化，但无法看出过去几天哪些时段最忙。按小时汇总现有请求和会话计数，可以补充这一视角，同时避免给每条请求增加统计操作。

## What Changes

- 在首页同时展示「请求数」与「在线会话峰值」热力图，使用正方形格子按小时展示最近 7 天的数据。
- 后端复用现有累计请求计数和在线会话计数，由每个实例的共享任务定时采样，在内存中保留固定数量的小时格子。
- 添加默认关闭的 `jt808-server.features.dashboard.metrics-heatmap.enabled` 开关。后端通过 `server-info` 返回实际启用状态，前端据此显示热力图并查询历史。

## Capabilities

### New Capabilities

- `jt808-dashboard-metrics-heatmap`：定义小时汇总、内存历史、首页热力图和前后端共用的启用行为。

### Modified Capabilities

无。

## Impact

涉及 JT/T 808 Dashboard 后端自动配置、`server-info`、新增历史查询接口和前端首页。复用现有 Dashboard 请求累计计数与会话管理器的在线计数，现有 `metrics/basic` SSE 继续提供实时指标。
