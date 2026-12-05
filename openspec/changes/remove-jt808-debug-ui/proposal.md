## Why

旧 JT/T 808 调试前端是实验项目。新版 Dashboard 已承接报文编解码调试，Codec Studio 已承接动态字段编辑。移除旧前端及其专用请求分支，可以减少构建入口和维护范围。

## What Changes

- 删除旧调试前端源码、构建开关及其静态资源复制配置，同时更新许可核验和品牌导出清单。
- **BREAKING** Dashboard 实体编码接口移除 `bodyClass: "dataField"` 特殊分支，沿用未知实体类的 HTTP 400 响应。
- 保留 Dashboard 编解码路由、Java 调试服务和 Codec Studio 的动态字段能力。

## Capabilities

### New Capabilities

- `jt808-dashboard-packet-debugging`：明确 Dashboard 报文调试接口和实体编码请求范围。

### Modified Capabilities

无。

## Impact

- `debug/jt/` 下的旧前端及 Java 调试模块的构建配置。
- JT/T 808 Dashboard 编码服务及回归测试。
- 前端许可核验、静态资源来源说明和品牌导出清单。
