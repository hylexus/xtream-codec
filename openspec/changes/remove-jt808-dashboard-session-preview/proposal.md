## Why

仪表盘首页的「最近会话」实际显示按终端号排序的前五条指令会话。筛选、排序、列设置、搜索和行操作没有接入实际行为，而侧栏已提供完整的会话列表入口。

## What Changes

- 移除首页的会话预览表及其列表请求。
- 指令服务和附件服务的会话列表继续通过侧栏访问。

## Capabilities

### New Capabilities

- `jt808-dashboard-overview`：规范仪表盘首页展示的概览内容及会话入口。

### Modified Capabilities

无。

## Impact

涉及 JT/T 808 控制台的 `DashboardOverview` 与 `SessionsPreviewTable`。首页继续使用指标与运行环境数据源，会话列表 API 继续由专用页面调用。
