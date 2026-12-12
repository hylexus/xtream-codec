## Why

指令会话和附件会话列表只能按默认顺序翻页。排查长时间未通信的终端或查看刚上线的会话时，用户需要对全部匹配记录排序。

## What Changes

- 两个页面支持按会话 ID、终端号、创建时间和最后通信时间单列排序。指令会话和附件会话默认按创建时间降序，优先展示新上线的会话。
- 服务端先筛选、排序，再分页。无筛选条件时直接读取会话总数。
- 仅按最后通信时间排序时保存每个匹配会话的时间值，排序和展示使用同一个值。

## Capabilities

### New Capabilities

- `jt808-dashboard-session-sorting` 定义两类会话的排序、分页和表头交互。

### Modified Capabilities

无。

## Impact

涉及 `jt-808-server-dashboard-spring-boot-starter-reactive` 的会话查询接口、`jt-808-server-dashboard-ui` 的会话表格及相关测试。新增可选查询参数，响应结构不变。沿用现有依赖、公共会话管理接口和报文处理流程。
