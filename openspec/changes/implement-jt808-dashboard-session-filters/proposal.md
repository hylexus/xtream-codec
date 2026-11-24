## Why

JT/T 808 控制台的在线会话页虽然渲染了筛选、排序、列设置和搜索控件，但这些控件没有参与请求或数据展示。后端已经支持按终端 ID、协议版本和传输协议查询，现在需要让前端真正接入这些查询能力。

## What Changes

- 统一会话列表的搜索参数为 `keyword`，支持按终端号和会话 ID 搜索，迁移仓库内调用会话列表的示例页面并移除旧查询参数 `terminalId`。
- 增加协议版本和传输协议的有效筛选控件。
- 从会话查询 DTO 和过滤逻辑中移除冗余的 `serverType` 参数，并为可选查询字段补充 Jspecify `@Nullable` 标注。
- 在查询条件变化时回到第 1 页，并把当前条件纳入 SWR 请求 key。
- 让指令服务和附件服务会话页复用同一套筛选流程。
- 在排序和列设置后端行为明确前，移除会话表中误导用户的无效工具栏控件。
- 为 JT/T 808 控制台共用分页条接入 HeroUI 省略号，并将在线会话列表的条数汇总集中到表格底部。
- 为在线会话列表增加指定页跳转及每页条数选择，并压缩表格顶部筛选栏。
- 稳定在线会话表列宽，保持表头单行，并用不同颜色区分 TCP 和 UDP。
- 调整在线会话表的单元格层次、行分隔和操作按钮样式，便于扫读终端号和时间。
- 在在线会话表中使用不同颜色的标签区分协议版本。
- 让重置清除全部查询条件，并提供按当前条件刷新会话列表的操作。
- 在两类在线会话列表的响应和表格中增加客户端 IP 和源端口。
- 在现有创建时间和最后通信列中按列表响应时刻显示相对时间，并保留精确时间提示。

## Capabilities

### New Capabilities

- `jt808-dashboard-session-filters`: 为 JT/T 808 指令服务和附件服务在线会话列表提供后端查询筛选能力。

### Modified Capabilities

无。

## Impact

- `ext/jt/jt-808-server-dashboard-ui/src/components/sessions/table.tsx`
- `ext/jt/jt-808-server-dashboard-ui/src/components/sessions/session-time.tsx`
- `ext/jt/jt-808-server-dashboard-ui/src/components/sessions/pagination-controls.tsx`
- `ext/jt/jt-808-server-dashboard-ui/src/components/sessions/filters.tsx`
- `ext/jt/jt-808-server-dashboard-ui/src/components/filter-option-group.tsx`
- `ext/jt/jt-808-server-dashboard-ui/src/components/sidebar.tsx`
- `ext/jt/jt-808-server-dashboard-ui/src/components/page-pagination.tsx`
- `ext/jt/jt-808-server-dashboard-ui/src/components/ui/data-table.tsx`
- `ext/jt/jt-808-server-dashboard-ui/src/components/ui/table-card.tsx`
- `ext/jt/jt-808-server-dashboard-ui/src/hooks/use-page-list.ts`
- `ext/jt/jt-808-server-dashboard-ui/src/types/index.ts`
- `ext/jt/jt-808-server-dashboard-spring-boot-starter-reactive/src/main/java/io/github/hylexus/xtream/codec/ext/jt808/dashboard/domain/dto/Jt808SessionQueryDto.java`
- `ext/jt/jt-808-server-dashboard-spring-boot-starter-reactive/src/main/java/io/github/hylexus/xtream/codec/ext/jt808/dashboard/domain/vo/Jt808SessionVo.java`
- `ext/jt/jt-808-server-dashboard-spring-boot-starter-reactive/src/main/java/io/github/hylexus/xtream/codec/ext/jt808/dashboard/controller/BuiltinJt808DashboardSessionController.java`
- `quick-start/jt/jt-808-server-quick-start-with-storage-ui/src/pages/terminal-list.vue`
- `quick-start/jt/jt-1078-server-quick-start-ui/src/pages/flv-player-demo-with-808-sessions.vue`
- `debug/jt/jt-1078-server-spring-boot-starter-debug-ui/src/pages/flv-player-demo-with-808-sessions.vue`
- 新增会话筛选 UI 组件和 OpenSpec 能力文档。
- 不新增依赖。会话查询 DTO 增加 `keyword`，移除 `terminalId` 和 `serverType` 查询参数。
