## Why

当前会话页面的地址只体现服务类型，`/threads` 也没有体现页面实际展示的调度器指标。统一页面路径后，用户可以从地址辨认页面内容。

## What Changes

- 将在线会话归到 `/sessions/` 下，将事件订阅方归到 `/events/subscribers`，并为请求映射、线程转储和调度器指标使用明确的页面路径。
- 更新侧栏、页头元信息和首页订阅者详情入口。
- **BREAKING** 移除六个旧页面路径。访问这些地址时显示页面找不到提示。
- 为页面找不到和未处理的页面异常提供统一的中文错误页及恢复入口。

## Capabilities

### New Capabilities

- `jt808-dashboard-navigation`：定义控制台页面地址、导航入口和页面错误处理。

### Modified Capabilities

无。

## Impact

涉及 `jt-808-server-dashboard-ui` 的页面路由与站内链接。受影响的收藏和外部链接需改用新地址。页面数据继续通过现有 Dashboard API 获取。
