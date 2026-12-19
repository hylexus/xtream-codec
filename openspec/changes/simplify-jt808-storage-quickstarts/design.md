# Design

## Context

动机见 [proposal.md](proposal.md)，验收行为见 [需求增量](specs/jt808-storage-quickstarts/spec.md)。源码配置默认选择 ClickHouse 和 MinIO，现有 Compose 同时启用三套数据库。写入由 Composite 分发，读取由 `DemoQueryController` 发现具体实现并按 `st` 路由。两个查询 DTO 只在 `PageableDto` 上增加了 `st`。

两版都先写附件元数据再上传对象。阻塞版捕获异常、非阻塞版恢复为 `false` 后仍可能构造成功应答。预览地址依赖匿名桶和容器内部主机名。两个模块目前均无独立的 `src/test` 测试，源码构建默认关闭 Quick Start UI。

## Goals / Non-Goals

**目标**

- 让读者从同名 Handler、Service 和 Mapper 对照阅读两个独立应用，复用同一份数据验证结果。把阻塞与异步调用的差异限制在实际执行 I/O 的地方。
- 用一套可重复运行的环境验证报文、附件和预览，明确存储失败时终端和浏览器能观察到的行为。

**非目标**

- 不新增公共 Java 模块、存储 SPI、消息队列、数据库迁移框架、分布式事务或完整终端模拟器。不实现通用断点续传、对象对账或生产级权限系统。
- 不改核心协议编解码、框架事件 API、Dashboard 和独立附件示例，不以文件数量设验收门槛。

## Decisions

### 1. 两个独立应用保留 MyBatis

| 环节 | Blocking | Nonblocking |
| --- | --- | --- |
| Web 与业务 | Spring MVC、虚拟线程、普通返回值 | Spring WebFlux、Reactor 组合 |
| 数据访问 | MyBatis-MP、JDBC、MySQL Connector/J | reactive-mybatis-support、R2DBC、`io.asyncer:r2dbc-mysql` |
| 对象存储 | AWS SDK for Java 2.x `S3Client` | 同一 SDK 的 `S3AsyncClient` |
| 本地分片 | 虚拟线程上使用 `FileChannel` 按偏移写入 | 同样按偏移写入，阻塞文件操作交给 `boundedElastic` |

沿用各自的 MySQL Mapper 和 XML，使读者能直接参考 MyBatis 集成。改用 `JdbcClient` 或 `DatabaseClient` 会同时改变两版的持久层用法。共享 SQL 初始化脚本、部署和前端，允许少量 Java 重复，方便单独复制示例。

应用直接注入具体的 `TraceLogService`、`AttachmentInfoService`、`AttachmentFileService`、`ObjectStorageService` 和 `LocationService`。去掉数据库名称后缀、仅转发的接口和 Impl、存储条件装配、Logging、Composite、`@DS`、`DatabaseRouter` 与 ClickHouse 方言。保留协议服务自身的条件配置。根构建脚本中只移除确认没有其他使用者的依赖管理项。

### 2. 只在生命周期边界采集一次报文

保留 `EventBasedJt808RequestLifecycleListener` 和 `Jt808TraceLogSubscriber`。监听器在回调内复制异步写入需要的值，订阅者按事件调用 Service 和 Mapper。这样普通业务 Handler 无需逐个调用数据库，也不会把待释放的 Netty 缓冲区交给异步任务。

- 两版沿用 `jt_808_request_trace_log`、`jt_808_response_trace_log` 和 `jt_808_alarm_attachment_info`。请求与响应可以乱序到达，继续按 `request_id` 左连接，保留独立的 `trace_id` 和分包序号。合表会引入更新顺序问题。
- 当前转换器把 `rawHexString()` 同时写入两个请求字段。指令帧仅保留线上 HEX，使用回调原始载荷并核对边界，首尾分隔符各出现一次。用含转义序列的帧验证，避免以普通心跳推断转义语义。保留响应 HEX。附件数据分片不套用指令帧边界规则。
- 新表的网络类型存可读名称，版本存协议数值。在映射边界保持两版对外的版本标签一致，移除无用途的重复枚举和处理器。保留 MyBatis 实际需要的绑定配置。
- 阻塞版将 JDBC 写入调度到适合阻塞工作的虚拟线程，移除显式 `Schedulers.parallel()` 切换。非阻塞版组合 Mapper 返回值，不在业务方法内等待 Future。每个事件独立记录和处理写入异常，保证后续事件仍能消费。

### 3. 附件上传只有一条完成路径

沿用 `0x0200` 报警触发 `0x9208` 的流程。定位处理器独立订阅附件指令发送并记录下发错误，直接返回确认定位的 `0x8001`。两种报文的实际发送顺序由各自的写入决定。

`0x1210` 登记元数据，`0x1211` 准备临时文件，`0x30316364` 按偏移写入，`0x1212` 触发完成处理。移除未使用且等待 Future 的文件写入分支。非阻塞版对目录创建、写入和清理统一隔离，不能只包装写入。

1. 完成处理等待该文件已提交的写入结束，检查写入错误和声明大小。临时路径限制在配置目录内，对象键用统一的 `/` 分隔，原文件名作为展示信息。
2. 应用启动时检查并按需创建示例私有桶。客户端使用可配置的 endpoint、region、凭据和 path-style 寻址。通过文件上传 API 将临时文件送入 RustFS，避免将大文件一次读入内存。
3. 上传成功才插入包含对象键的 MySQL 元数据。完成两步后清理临时文件并返回 `0x9212` 成功。清理异常单独记录，不改变成功结果。
4. 写入、上传或入库失败时终止成功路径，保留现有临时文件和可定位的错误。存储故障不伪装成缺失分片，也不要求实现补传协议。对象已上传而数据库失败时记录对象键，供人工清理。

### 4. 浏览器通过应用访问附件

保留列表里的 `previewUrl`，返回相对于当前站点的路径。建议在现有 `/api/jt-808-quick-start-with-storage/v1/data-query` 下增加 `GET /attachment-info/{id}/preview`，用记录 ID 查对象键，禁止客户端任意指定桶或路径。由后端流式读取，处理内容类型、长度、单段 Range、流关闭和客户端取消。记录或对象缺失返回 404，存储访问失败不能冒充文件缺失。

相比公开读或预签名直链，同源预览避免在浏览器暴露容器地址，也省去配置第二个外部 S3 地址。代价是应用承担传输开销。桶私有仅限制直接访问，示例的预览接口仍面向本地演示，文档明确部署到公网前需增加访问控制。

### 5. 前后端只保留业务参数

- 保留 `/trace-log`、`/attachment-info`、`/server-config` 和原有指令接口。两个列表直接绑定 `PageableDto`，统一 `pageNumber` 和 `pageSize`。按时间排序后加唯一键打破并列，避免同一秒多条记录重复翻页。报文查询以关联结果为准，计数和列表采用一致的连接条件。
- 移除 `st`、服务路由和选库请求。首页保留运行模式、协议端口、入门步骤、功能入口与 Dashboard 链接，仅返回展示所需信息。终端列表继续复用 Dashboard 会话接口，保留 `0x8104` 与 `0x0104` 的关联和等待超时。
- 前端同步去掉重复 HEX 列和存储选项类型。开发代理沿用当前 API 前缀，源码启动时可单独运行 UI 或显式构建静态资源。

### 6. 共用部署文件，按服务名选择版本

在 `quick-start/jt/jt-808-server-quick-start-with-storage/` 放置 `compose.yaml`、`.env.example`、`demo.py` 和共用 README。该目录不注册为 Gradle 模块。两个应用各保留一份 `application.yaml`，用环境变量覆盖 MySQL、S3 和 `ATTACHMENT_SERVER_IP`，移除镜像入口里的旧 Profile。

- 默认仅启动中间件供 IDE 使用。通过 `.env` 的 `COMPOSE_PROFILES` 选择 `blocking` 或 `nonblocking`，使用普通的 `up -d` 和 `down`。切换前先关闭再修改配置。单文件体验时可以显式指定服务名，结束时用 `docker compose --profile "*" down`。
- `compose.yaml` 引用带版本标签的预构建镜像，应用镜像前缀和标签分别用 `JT808_IMAGE_PREFIX`、`JT808_IMAGE_TAG` 覆盖。`.env.example` 用 `COMPOSE_FILE=compose.yaml` 选择预构建镜像。本地构建脚本和启动命令显式加载 `compose.override.yaml`，补充本地镜像名、构建路径和拉取策略。
- 使用 Docker Compose 2.23.1 起提供的 `configs.content` 将建表 SQL 挂载到 MySQL 初始化目录。VuePress 直接引用主配置与可选的终端脚本，读者复制一份 YAML 即可启动，无需单独发布压缩包。
- HTTP 使用 8888，指令 TCP/UDP 使用 3927/3721，附件 TCP/UDP 使用 3824/3618。Compose 明确映射 UDP。下发地址默认为本机模拟终端可达的 `127.0.0.1`，真机改为终端可达地址，与监听地址和容器服务名分开。
- 使用独立命名卷、已验证的固定镜像版本和仅供本机的示例配置。脚本使用 `CREATE TABLE IF NOT EXISTS`，不执行删表。保留原有应用模块名、打包入口和前端构建开关。

## Risks / Trade-offs

- [SDK 与镜像兼容性] 用实际 RustFS 版本验证两种客户端的建桶、文件上传和范围读取，记录镜像标签及运行架构。仅编译通过不能证明兼容。
- [两个存储无法原子提交] 先上传可减少无效预览记录。明确对象残留和临时文件清理方式，不引入跨存储事务。
- [异步写入和测试时序] 按请求标识有限等待落库，用故障注入验证下一条事件仍被处理，避免依赖固定延时。
- [新旧配置混用] 配套发布前端和后端，记录旧开关、字段和目录变化。新表初始化脚本不承担旧表升级职责。

## Migration Plan

1. 保留原配置、镜像、数据卷及需要的备份。停止占用相同端口的旧应用，使用独立的新示例卷，避免直接复用旧 MySQL 表和 MinIO 数据目录。
2. 依照共用 README 配置连接和真机地址，分别启动两版，核对心跳、第二页、上传预览及版本切换。旧客户端移除选库字段，按新分页和 HEX 字段读取数据。
3. 回退时停止新环境，保留新卷，恢复原代码、配套 UI、镜像、配置和原卷。新旧环境间无自动数据复制。
