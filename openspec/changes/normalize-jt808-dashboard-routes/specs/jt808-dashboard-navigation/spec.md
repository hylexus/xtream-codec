## Purpose

定义 JT/T 808 控制台的页面地址与站内导航，使用户能够通过地址辨认所访问的页面，并在使用菜单、首页入口或直接访问时看到对应的页面。

## ADDED Requirements

### Requirement: 控制台使用与页面内容对应的地址

控制台 MUST 在部署路径下提供以下页面地址，并在对应的侧栏入口和页头显示页面信息。

| 页面地址 | 页面 |
| --- | --- |
| `/sessions/instruction` | 指令服务在线会话 |
| `/sessions/attachment` | 附件服务在线会话 |
| `/events/subscribers` | 数据订阅 |
| `/request-mappings` | 请求映射 |
| `/thread-dumps` | 线程转储 |
| `/schedulers` | 调度器指标 |

#### Scenario: 通过侧栏或直接访问页面

- **WHEN** 用户点击可见的侧栏入口，或在支持页面回退的部署中直接访问相应地址
- **THEN** 控制台显示对应页面及页头，且侧栏中的对应入口处于选中状态
- **AND** 指令和附件会话入口根据相应服务的启用状态展示

#### Scenario: 从首页查看事件订阅方

- **WHEN** 用户点击首页的订阅者详情入口
- **THEN** 控制台打开 `/events/subscribers`

### Requirement: 已移除的页面地址按未匹配路由处理

控制台 MUST 移除 `/instruction`、`/attachment`、`/subscriber`、`/mappings`、`/dump` 和 `/threads` 对应的页面路由。

#### Scenario: 打开已移除的页面地址

- **WHEN** 用户访问任一已移除的地址
- **THEN** 用户看到统一的 404 页面，地址栏保留原地址

### Requirement: 控制台提供统一的页面错误提示和恢复入口

控制台 MUST 使用统一的中文页面展示 404 和未处理的路由加载或页面渲染错误，延续控制台的深浅主题选择，并提供返回首页入口。

#### Scenario: 打开不存在的页面地址

- **WHEN** 用户访问任一无法匹配的页面地址
- **THEN** 页面显示状态码 404 和「页面未找到」
- **AND** 用户可点击「返回首页」打开控制台首页

#### Scenario: 页面加载或渲染异常

- **WHEN** 路由加载或页面渲染发生未处理的异常
- **THEN** 页面显示状态码 500 和「页面加载失败」
- **AND** 用户可返回首页，或点击「重新加载」重试当前页面
