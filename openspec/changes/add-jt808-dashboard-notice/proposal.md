## Why

JT/T 808 控制台需要在各业务页面提示当前部署的用途，例如告知访问者开发演示环境的使用范围。

## What Changes

- 增加可选的服务端部署通知标题、正文和 HeroUI 语义样式，通过现有 `server-info` 返回。
- 在控制台共用布局的内容区顶部显示通知，允许用户关闭并继续浏览。

## Capabilities

### New Capabilities

- `jt808-dashboard-notice` 提供部署级通知的配置、显示和关闭。

### Modified Capabilities

## Impact

- 涉及 JT/T 808 Dashboard 自动配置、服务信息响应、前端共用布局和快速入门配置示例。
