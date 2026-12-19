# Proposal

## Why

两个带存储的 JT/T 808 示例要求读者先理解多库写入、查询路由和对象存储开关，才能追踪一条心跳如何入库。借替换旧 MinIO 镜像的机会，统一存储环境，让读者用同一组数据对照阻塞式与非阻塞式实现。

## What Changes

- **BREAKING** 两版仅支持 MySQL 与 RustFS。移除 PostgreSQL、ClickHouse、MinIO、仅打印日志的存储实现、多数据源、组合分发及对应开关。用一份 Compose 和 MySQL 初始化脚本替换各自的三套启动示例。
- 保留两个独立的 Java 模块。阻塞版沿用 Spring MVC、虚拟线程、MyBatis-MP 与 JDBC，非阻塞版沿用 WebFlux、reactive-mybatis-support 与 R2DBC。保留注册、鉴权、定位报警、指令下发、生命周期事件和 Dashboard。
- 保留请求、响应和附件元数据三张表，隔离单条报文写入失败。苏标附件先写本地分片，再经 AWS SDK for Java 2.x 上传到 RustFS 私有桶，元数据保存成功后才能确认完成。
- **BREAKING** 两版共用的 Quick Start UI 和查询 API 移除选库参数 `st` 与存储选项列表，统一分页和请求 HEX 展示。附件通过应用同源地址预览，移除公开桶直链。
- 补齐源码和容器启动说明、代码阅读入口、无需真机的心跳验证步骤及附件上传示例，给出两版的成功和失败验收用例。

## Capabilities

### New Capabilities

- `jt808-storage-quickstarts`：定义两版示例共用的启动方式、协议交互、报文持久化、附件存储与预览、查询界面和入门验证行为。

### Modified Capabilities

## Impact

- 涉及 `quick-start/jt/` 下的 `jt-808-server-quick-start-with-storage-blocking`、`jt-808-server-quick-start-with-storage-nonblocking` 和 `jt-808-server-quick-start-with-storage-ui`，以及共用部署文件、根 README、模块 README 和相关 Gradle 依赖声明。
- 使用旧配置、旧表结构或旧前端的示例用户需按迁移说明切换。保留旧数据卷，默认使用独立的新示例环境，不自动迁移或删除存量数据。
- 不修改框架 API、Dashboard 接口、独立附件示例或其他协议模块。现有 `server-quickstart-module` 约束 X-IoT 示例，`jt-808-server-builder` 约束构建器，两者均保持原有行为。
