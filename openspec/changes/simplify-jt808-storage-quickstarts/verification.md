# 验证记录

2026-12-18 在 macOS 主机上验证，Docker 镜像架构为 `linux/arm64`。使用 JDK 21、Gradle Wrapper 9.9.4、Node.js 22、Docker 29.10.2 和 Compose 5.8.1。镜像为 `mysql:9.7.2`、`rustfs/rustfs:1.0.7` 和 `m.daocloud.io/docker.io/library/eclipse-temurin:21-jre`。两个应用从本地源码构建，均使用 AWS SDK for Java 2.46.0。

## 环境和构建

在仓库根目录执行以下命令。集成测试需独占协议端口，先停止正在运行的示例应用，只启动中间件。

```sh
base=quick-start/jt/jt-808-server-quick-start-with-storage
(cd "$base" && docker compose --profile "*" config -q && docker compose up -d --wait mysql rustfs)
(cd "$base-ui" && mise exec -- pnpm build)
b=:quick-start:jt:jt-808-server-quick-start-with-storage-blocking
n=:quick-start:jt:jt-808-server-quick-start-with-storage-nonblocking
JT808_STORAGE_IT=true mise exec -- ./gradlew --console=plain -q \
  -Pxtream.frontend.build.jt-808-server-dashboard-ui.enabled=true \
  -Pxtream.frontend.build.jt-808-server-quick-start-with-storage-ui.enabled=true \
  -Pxtream.backend.build.debug-module-fatjar.enabled=true \
  -Pxtream.backend.build.checkstyle.enabled=true \
  -Pxtream.backend.build.errorprone.enabled=true \
  -Pxtream.backend.build.license-checker.enabled=true --no-parallel --continue \
  "$b:clean" "$b:test" "$b:check" "$b:checkLicenses" "$b:bootJar" \
  "$n:clean" "$n:test" "$n:check" "$n:checkLicenses" "$n:bootJar"
mise exec -- ./gradlew -q "$b:dependencies" --configuration runtimeClasspath \
  "$n:dependencies" --configuration runtimeClasspath
mise exec -- "$base/build-local-image.sh" blocking
mise exec -- "$base/build-local-image.sh" nonblocking
```

- 两个模块各 5 个附件测试、1 个 MySQL 集成测试，合计 12 个通过，无跳过。常规测试无需 Docker，`JT808_STORAGE_IT=true` 启用真实数据库和 HTTP 验证。单独补跑时为 `:test` 添加 `--rerun`，避免复用跳过集成测试的结果。
- Checkstyle、Error Prone、许可头检查、前端构建和打包通过。Vite 提示主包超过 500 kB。解包检查到 `static/quickstart-ui/index.html` 和 Dashboard 依赖内的 `static/dashboard/808/index.html`。
- 两个应用分别用 `bootRun` 从源码启动，无需激活 Profile。阻塞版仅一个 DataSource，非阻塞版仅一个 ConnectionFactory。运行时依赖与 JAR 核对到 MySQL Connector/J 9.7.0 或 R2DBC MySQL 1.4.2，不含多数据源路由、ClickHouse、PostgreSQL、MinIO。
- 源码入口由 Gradle 验证，未操作图形 IDE。没有修改 VuePress 引用的源码片段，未构建文档站。

## 运行和切换

在共用目录执行。每次启动后等待 `/api/jt-808-quick-start-with-storage/v1/data-query/server-config` 可访问，再执行脚本。SQL 与可选 MP4 命令见[共用指南](../../../quick-start/jt/jt-808-server-quick-start-with-storage/README.md)。

```sh
docker compose up -d server-blocking
docker compose ps
python3 demo.py
python3 demo.py --attachment
docker compose stop server-blocking
docker compose up -d server-nonblocking
docker compose ps
python3 demo.py
python3 demo.py --attachment
docker compose stop server-nonblocking
docker compose up -d server-blocking
docker compose ps
python3 demo.py
```

| 场景 | 实测结果 |
| --- | --- |
| 初始化与切换 | 空卷启动仅有 MySQL、RustFS 两个健康服务。建三张表，插入样本后重跑 schema 仍在。完整部署每次恰有三个运行容器。两版用同一组卷互查报文和 PNG，预览字节相同。 |
| 协议和指令 | HTTP 8888 可用，TCP 3927/3824、UDP 3721/3618 均有实际应答。模拟终端完成注册、鉴权、心跳和普通定位，附加项 0x64、0x65、0x66、0x67 均下发含原报警标识的 0x9208，地址 127.0.0.1，端口 3824/3618。 |
| 报文采集 | 用 2013 心跳、2019 心跳和两片 2019 定位交叉读写，核对 TCP/UDP、V2013/V2019、分包标志和序号。两片 requestId 不同，traceId 相同。无响应记录仍可查询。流水号 0x7e7d 的 UDP 心跳保留两种转义字节和首尾标识，响应 HEX 与终端收到的字节一致。 |
| 单事件失败 | 在隔离的示例库临时设置仅匹配指定终端和心跳流水号的 INSERT 失败触发器。两版失败帧和后续帧均获 0x8001。日志包含失败 requestId，阻塞版运行在虚拟线程。按每 100 ms 一次、最多 50 次轮询，后续心跳和应答已入库。测试触发器已清理。 |
| 附件完成 | 从 0x1210、0x1211、多片 0x30316364 到 0x1212，PNG 和 MP4 均收到 0x9212 成功，回读与原文件相同。FileChannel 仅以 WRITE 打开已创建的 UUID 临时文件，避免漏发开始消息时自动建文件。两版单测覆盖乱序、空洞、文件名越界、声明大小不符、写入失败、对象失败、数据库失败、清理失败和应答顺序。 |
| 私有存储和预览 | 启动自动建桶，重启及换版复用。匿名直读 403，图片类型 image/png，视频范围请求 206，Content-Range 与字节正确。无记录及临时构造的缺失对象记录均为 404，测试记录已清理。两版各中断 60 次预览后均能再次完整读取 512 KiB 测试附件。未进行长期内存或连接泄漏压测。 |
| 页面 | 用 Playwright 和无头 Chrome 检查 Vite 与内嵌页面。首页显示模式和四个协议端口，配置无凭据，Dashboard 与会话可访问。列表无 st，均能翻第二页，总数一致且无重复。相同时间和空页由集成测试覆盖。浏览器同源播放 2 秒 MP4。 |
| 参数查询 | 浏览器点击查询，模拟终端按 0x8104 流水号回复 0x0104，页面显示参数 0x0001 的值 111。第二次故意不回，1 秒后两版均返回 HTTP 504，页面显示超时并解除加载。 |

## 单文件 Compose 与应用选择

2026-12-19 使用 Compose 5.8.1、独立的项目名、空数据卷和本机已有的阿里云 `0.11.0` 镜像。在临时目录中仅放入 `compose.yaml`，不带本地构建配置、SQL 文件、.env 或源码。未选择应用时 `docker compose config --services` 仅列出 MySQL 和 RustFS。执行 `docker compose up -d server-blocking` 后，MySQL 使用内嵌 SQL 初始化，三个容器正常运行。配置 `COMPOSE_PROFILES=blocking` 后执行 `docker compose down`，无残留容器。

将 `.env` 改为 `COMPOSE_PROFILES=nonblocking` 后用 `docker compose up -d` 启动。两版分别使用外部的 `demo.py --attachment` 验证心跳、报警、上传和预览，范围读取成功，附件总数由 1 增至 2。再次使用普通 `down` 关闭，确认无残留容器。测试结束仅清理隔离项目的卷。

在 `docs/` 运行 `mise exec -- pnpm docs:build`，从生成的 `with-storage.html` 提取 YAML、.env 和 Python 代码块。除末尾换行外，YAML 和 Python 与源码一致。用提取的 YAML 和 .env 在新项目中分别执行两次 `docker compose up -d`、`docker compose down`，关闭后再切换应用。两版均通过心跳和附件测试，切换后可见两条附件记录，关闭后未残留容器。共用前端 `pnpm build` 通过。

先前使用 Skopeo 验证过仅本机可达的临时仓库传输。未在本次单文件验证中重新拉取公网镜像，也未测试私有 Harbor 认证。

## 本地构建和多架构发布脚本

2026-12-19 从仓库根目录和共用目录分别运行 `build-local-image.sh blocking`、`build-local-image.sh nonblocking`，用独立的 Compose 项目名构建本机架构镜像。脚本只构建镜像，不启动应用。检查两个脚本的 Shell 语法和无效参数处理，模拟 Docker 命令核对阿里云和自定义前缀、项目版本标签、构建路径及首个镜像失败后停止的行为。

验证 `build-and-push-images.sh` 时，在内存中将 `--push` 替换为本地 OCI 归档输出。两版归档均含 `linux/amd64`、`linux/arm64`，四个镜像的启动入口正确，`/app/app.jar` 与对应模块的 Gradle 产物逐字节一致。未推送到远端，未在 amd64 主机上运行。

## 定位应答与附件指令独立发送

两版 `LocationMessageHandlerTest` 分别模拟 `0x9208` 写入挂起和写入失败。修正前，前者导致定位处理超时，后者导致定位处理报错。修正后，两种场景均返回成功的 `0x8001`，应答关联原 `0x0200` 的消息 ID 和流水号。挂起场景同时验证下发链已订阅。两版共 4 项定位回归和 10 项附件测试通过，主源码与测试源码的 Checkstyle 均通过。此轮为处理器级测试，未接入真机。

## 范围与限制

使用本机模拟终端，未接入物理终端，未验证其他 CPU 架构。预览接口仅供本地演示。对象上传与数据库写入无分布式事务，残留对象排查和旧环境回退方法见共用指南。未修改核心框架、独立附件示例或 Dashboard 源码。

执行 `openspec validate simplify-jt808-storage-quickstarts --strict`、`git diff --check`、`git diff HEAD --check`，并核对新增文件空白与 README 相对链接。
