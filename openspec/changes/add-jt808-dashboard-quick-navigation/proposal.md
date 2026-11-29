## Why

控制台页头的放大镜缺少实际操作。侧栏收起或用户使用键盘时，需要从当前页面快速访问控制台功能。

## What Changes

- 将页头放大镜接为页面快速跳转，并支持 `⌘K` / `Ctrl+K` 打开。
- 搜索已启用的控制台页面，支持页面名称、关键词、键盘选择和点击跳转。

## Capabilities

### New Capabilities

- `jt808-dashboard-quick-navigation`：定义控制台快速跳转入口、匹配规则和键盘操作。

### Modified Capabilities

无。

## Impact

涉及控制台页头及侧栏导航配置。复用现有页面路由和服务启用状态。
