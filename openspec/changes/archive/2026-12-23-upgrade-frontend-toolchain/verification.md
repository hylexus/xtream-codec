# 验收记录

2026-12-22 在 macOS arm64 使用 Node.js 26.15.1、pnpm 12.30.1 和 JDK 21 验证。

## 已知依赖公告

各目录执行 `pnpm audit --registry=https://registry.npmjs.org --json`，包含开发依赖。JT/T 808 存储示例以本轮全仓升级开始时的工作区为基线，已包含此前的单项目升级。

| 项目 | 升级前 | 升级后 |
| --- | ---: | ---: |
| Codec Studio | 12 | 0 |
| JT/T 808 Dashboard | 33 | 0 |
| JT/T 1078 Dashboard | 22 | 0 |
| JT/T 808 存储示例 | 1 | 0 |
| JT/T 1078 示例 | 75 | 0 |
| JT/T 1078 调试页 | 75 | 0 |
| 文档站 | 16 | 0 |

升级前各项目合计 234 条，其中严重 10 条、高危 113 条、中危 97 条、低危 14 条，按 GHSA 编号去重后共 111 条。未读取 GitHub 仓库告警，也未触发远端工作流。

## 验证结果

- 七个项目的 `pnpm peers check` 均通过。`python3 -B build-script/license/check-materials.py` 完成七次冻结安装和生产构建，许可汇总、字体副本及双语材料均通过。许可脚本的 36 个 Python 测试和 1 个 Node.js 测试通过。
- Gradle 的两个示例、JT/T 808 Dashboard 和 Studio 前端任务均构建通过。通过本地临时初始化脚本跳过复制到后端资源目录的操作。未构建完整 Java 分发包。
- JT/T 808 Dashboard 的 10 个单元测试和 15 个浏览器测试、Studio 的 50 个单元测试和 10 个浏览器测试全部通过。两个 Dashboard 的入口和本次修改的组件通过 ESLint。
- 使用无头 Chrome 加载七份本地生产产物。通过模拟接口验证两个 FLV 播放器入口、存储示例首页与请求日志、两个 Dashboard 的会话列表、语言和事件筛选菜单、Studio 新建文档和编辑区。未连接真实终端、媒体流或后端服务。
- VuePress 渲染 156 个页面，生成 12697 字节的 `llms.txt`。验证站内搜索 DerivedField、结果跳转及注解页面，另用 Cheerio 读取生成的 HTML 并检查选择器结果，验证了 minimatch 的 Markdown 路径匹配。

## 兼容性与后续维护

- 三个 Vue 应用使用 TypeScript 6.0.3 和 Sass 1.109.0。vue-tsc 3.4.4 在 TypeScript 7 下无法加载 `./lib/tsc`，Vite 8 的 Sass 依赖范围要求 1.x。Studio 已用 TypeScript 7.1.2。两个 Dashboard 按 ESLint 插件的兼容范围保留 TypeScript 6.0.3 和 ESLint 9.39.5。
- 保留 pnpm 默认发布时间检查。本次锁定符合等待期的 @vitejs/plugin-react 6.3.1、lucide-react 1.94.0、@typescript-eslint 8.76.0 和 globals 17.15.0。
- VuePress 沿用 2.x RC 渠道。原镜像缺少部分 RC 元数据，文档站改用 npm 官方源。文档站对 minimatch、css-what 和 parse5 设置了跨主版本覆盖，上游放宽依赖范围后需复查并移除。
- 示例构建仍有大文件提示，Dashboard 调度器测试中出现一次 PressResponder 警告。文档构建有侧边栏配置和索引回退提示，已核对搜索和目录产物。
