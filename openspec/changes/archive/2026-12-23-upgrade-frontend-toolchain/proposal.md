# Proposal

## Why

七个前端独立锁定依赖，部分依赖已收到安全告警。开发环境和发布流程选择的 pnpm 版本不一致，难以复现修复结果。

## What Changes

- **BREAKING** 将仓库开发和 CI 前端构建环境统一到 Node.js 26 LTS 和 pnpm 12，更新配置与使用说明。
- 逐模块升级直接依赖和锁文件，移除已确认无用的依赖，核对已知公告。
- 通过冻结安装、生产构建、许可材料校验和现有测试验证兼容性。

## Capabilities

### New Capabilities

无。本次只维护构建工具和依赖。

### Modified Capabilities

无。保留现有页面行为、部署路径和 Java 分发方式。

## Impact

覆盖 Studio、两个 Dashboard、两个 quick-start、JT/T 1078 调试界面、文档站及相应构建流程。保留独立锁文件和原有构建入口。
