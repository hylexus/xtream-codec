## Context

`DashboardOverview` 通过独立的 `usePageList` 请求为 `SessionsPreviewTable` 提供数据。活跃会话计数来自指标数据，查看会话明细的侧栏入口已经存在。

## Goals / Non-Goals

- 首页展示运行概览，会话明细由专用页面提供。
- 本次变更范围为仪表盘首页。

## Decisions

从 `DashboardOverview` 删除预览表调用及对应的分页请求，删除仅供该处使用的 `SessionsPreviewTable`。运行环境紧接趋势图展示。

如果保留预览并补全真实的时间排序和交互，首页将继续承担与在线会话页重复的明细查询。两个会话页已经提供搜索、筛选和分页，因此复用侧栏入口。

## Risks / Trade-offs

首页预览原有的「查看全部」链接随表格移除。指令和附件会话的侧栏入口继续提供直接导航。
