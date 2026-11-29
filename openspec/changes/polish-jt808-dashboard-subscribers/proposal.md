## Why

事件订阅页显示了尚未接入的表格操作，订阅事件和元数据也直接显示为 JSON，难以快速查看。

## What Changes

- 移除占位的筛选、排序、列设置及搜索，提供真实的刷新、分页、每页条数与跳页。
- 复用在线会话页的紧凑表格和固定表头。订阅事件显示为标签，元数据展示常用字段并支持查看完整内容。

## Capabilities

### New Capabilities

- `jt808-dashboard-subscribers`：定义事件订阅列表的展示和操作。

### Modified Capabilities

无。

## Impact

涉及 `jt-808-server-dashboard-ui` 的事件订阅页及共用表格组件。复用 `event-publisher/subscribers` 的服务端分页。
