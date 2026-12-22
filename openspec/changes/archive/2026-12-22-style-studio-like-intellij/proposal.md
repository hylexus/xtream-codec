## Why

Studio 的大块品牌区、圆角卡片和高亮按钮占用了调试空间。将报文目录、编辑器和运行结果组织为 IntelliJ IDEA 风格的工具窗口，方便连续编辑和对照字段。

## What Changes

- 将报文目录、文档标签和运行结果排在紧凑的工作台中，使用细分隔线衔接各区域。
- 统一明暗底色、编辑器语法色和工具按钮，底部状态栏展示草稿状态。
- 将运行面板的圆点控制替换为可直接辨认的窗口操作图标。
- 为每个报文独立保留运行面板展开和最大化状态。
- 在左侧工具栏增加独立示例窗口与当前报文的运行快捷入口。

## Capabilities

### New Capabilities

### Modified Capabilities

- `studio-editor` 调整工作台配色、文档区和运行面板的视觉层级及控制方式。

## Impact

涉及 `xtream-codec-studio-ui` 的页面外壳、样式及 CodeMirror 主题。
