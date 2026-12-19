# Maven 适配指南

## 确认模块和依赖

以下是当前的对应关系。每次以源模块的 Gradle 脚本、根 `gradle.properties` 和根 `build.gradle.kts` 为准，已有 Maven 版的版本号可能落后。

| 模块 | Xtream starter | 模块特有依赖 |
| --- | --- | --- |
| `jt-808-server-quick-start` | `jt-808-server-spring-boot-starter-reactive` | Bouncy Castle |
| `jt-808-server-quick-start-with-dashboard` | `jt-808-server-dashboard-spring-boot-starter-reactive` | Bouncy Castle |
| `jt-808-attachment-server-quick-start-blocking` | Dashboard starter | Spring MVC |
| `jt-808-attachment-server-quick-start-nonblocking` | Dashboard starter | Reactor |
| `jt-808-server-quick-start-with-storage-blocking` | Dashboard starter | Spring MVC、MyBatis-MP、MySQL Connector/J、AWS SDK S3、Bouncy Castle |
| `jt-808-server-quick-start-with-storage-nonblocking` | Dashboard starter | MyBatis R2DBC、Commons Lang、R2DBC MySQL、AWS SDK S3、Bouncy Castle |

- 将 Gradle 项目依赖映射到 `io.github.hylexus.xtream` 发布坐标，沿用目标示例自己的 Maven groupId。用 `projectVersion`、`defaultSpringBootBomVersion`、`defaultJavaVersion` 确定依赖和工具链。示例自身的 Maven 版本与 Xtream 依赖版本分别维护。
- 目标 POM 已导入 Spring Boot 和 Xtream BOM。核对 `help:effective-pom` 或 `dependency:tree`，给 BOM 未覆盖的坐标补上源仓库实际使用的版本。特别检查 `cn.mybatis-mp:mybatis-mp-spring-boot-starter`、`pro.chenggang:mybatis-r2dbc-spring`、`io.asyncer:r2dbc-mysql`、`software.amazon.awssdk:s3`、`org.bouncycastle:bcprov-jdk18on` 和源码直接使用的注解。Gradle 根项目的依赖管理不等同于对外发布的 BOM。
- Maven 编译保留 `-parameters`、UTF-8、JDK release 及所需的 Lombok 注解处理。测试依赖使用 test scope，使用支持 JUnit 5 的 Surefire。沿用目标的 Spring Boot 插件配置。没有继承 Spring Boot parent 时，要显式将 `repackage` 绑定到构建；用 Gradle 模块的 `mainClass` 核对入口。检查产物确实有 `BOOT-INF/classes` 和 `BOOT-INF/lib`。留意 Maven 资源过滤，保留 YAML 中的 Spring 占位符与 Mapper XML 中的 MyBatis 表达式。

## 区分本地验证和正式依赖

- 优先验证目标版本的 Xtream BOM 和 starter 可由 Maven Central 或用户指定仓库解析。目标 POM 原有 GitHub Packages 配置供预发布包使用，凭据应通过用户现有的 Maven settings 注入。
- 源仓库的同版本构建与远端发布包可能不同。需要验证未发布代码时，参考 `build-script/maven/publish-to-maven-repository-local.sh` 的本地发布任务，仅发布测试需要的 Xtream BOM、starter 和传递模块。优先将 Gradle 的 Maven 本地仓库和 Maven 的 `maven.repo.local` 指向同一临时目录，避免用开发产物覆盖日常缓存里的同版本发布包。用实际 Maven 解析结果确认命中了本地产物。Dashboard starter 的本地构建需要启用 Dashboard 前端。
- 不用旧版 Xtream 依赖掩盖源码不兼容。源码与远端依赖还没配套时，报告本地验证结果和远端发布条件。公开示例的 POM 不应依赖开发机路径、临时仓库或本地凭据。

## 存储版 UI 和程序入口

- 两个存储版共享 `jt-808-server-quick-start-with-storage-ui`。保留源前端锁文件和 API 代理设置。同步 UI 源码时，检查 `vite.config.ts` 引用的 `build-script/license/frontend-notices.mjs` 及其许可清单、文本和相对路径。按目标目录布局调整，保证目标仓库可独立构建。
- 沿用目标已有的前端构建方式。首次增加存储版时，可以独立运行 `pnpm install --frozen-lockfile` 与 `pnpm build`，再通过 Maven resources 将 `dist` 放入两版 JAR 的 `static/quickstart-ui/`。前端产物由构建生成。另检查 Dashboard starter JAR 中的 `static/dashboard/808/index.html`，它与 Quick Start 首页是两套静态资源。若提供开发模式，按实际方式记录启动后端和 Vite 的命令。
- 存储版集成用例由 `JT808_STORAGE_IT=true` 开启。用隔离的 MySQL 和 RustFS 数据卷、正确的 JDBC 或 R2DBC 地址运行该用例。本机端口被占用时用单独的 Compose 项目和备用端口。默认构建中跳过的集成用例应在交付时单独说明。

## 容器和 README

- 共用目录 `jt-808-server-quick-start-with-storage` 包含 `compose.yaml`、`.env.example`、`demo.py` 和说明。直接拉镜像的 Compose 沿用上游 MySQL 建表配置、RustFS、`COMPOSE_PROFILES` 和镜像约定。镜像标签是已发布应用镜像的标签，与 Maven 示例自己的版本分开处理。
- 保留 Maven 本地构建方式时，使 Compose override、Dockerfile 的 `JAR_FILE`、Maven JAR 文件名和构建上下文一致。Gradle 的 `build/libs` 路径应改为实际 Maven `target/` 产物。若只提供拉镜像或 IDE 启动方式，无需移植 Gradle 专用构建脚本和自动加载的本地 override。
- 更新目标 README 的模块列表、JDK、Maven 命令和配套依赖版本。用 `docker compose config` 核对两种 profile，按需用 `demo.py` 验证心跳及附件。预构建镜像的结果不能作为 Maven 新构建产物通过测试的证据。
