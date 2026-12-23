# Design

## Context

三个 Vue 应用使用 vue-tsc，两个 Dashboard 和 Studio 使用 React，文档站使用 VuePress 2 RC。许可脚本按模块执行冻结安装和构建，Gradle 消费各自的静态产物。

## Goals / Non-Goals

让开发与发布使用一致工具，保留各模块独立构建能力。排除业务重构、Java 依赖升级和发布操作。

## Decisions

- mise 和 CI 跟随 Node.js 26 LTS 的补丁，pnpm 固定为 12.30.1，避免浮动版本改变锁文件。迁移旧配置并限制依赖脚本。
- 优先稳定版本，VuePress 沿用现有 RC 渠道。按实际 peer 范围、构建及测试选择兼容版本，记录例外，保留类型检查。
- 保持七份锁文件，按原有路径执行安装和验证。对照 npm 公告处理可修复的传递依赖，GitHub 状态单独说明。

## Risks / Trade-offs

- 跨主版本可能影响路由、分包和样式 → 运行现有测试并用浏览器检查关键入口。
- 新包可能缺少许可正文 → 核对上游材料，保留现有校验。

## Migration Plan

先统一工具版本，再按框架更新并验证锁文件。回退时一并恢复对应清单、锁文件、配置和 CI 版本，重新冻结安装。
