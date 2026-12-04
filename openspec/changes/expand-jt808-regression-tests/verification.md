# 验证记录

## 回归结果

- 下行封帧验证发现，正文的 `readerIndex` 非零时，分包会从缓冲区起点复制。后续分包加密抛出异常时，已组装的帧和正文引用未能全部释放。修复后，固定报文向量和引用计数断言均通过。
- 报文调试原有实现在缺包、重复包、混组和混入完整报文的四个回归场景中失败。合并前校验报文头、分包总数和序号后，非法组合返回 `400`，同组乱序分包仍能按序合并，单条分包仍可查看原始报文和诊断。

## 后端验证

在仓库根目录执行，启用 Checkstyle 和 Error Prone。JT/T 808 服务模块通过 390 个测试，控制台后端通过 28 个测试，两个模块的许可证检查均通过。

```sh
JAVA_HOME="$(mise where java)" ./gradlew --offline \
  :ext:jt:jt-808-server-spring-boot-starter-reactive:check \
  :ext:jt:jt-808-server-dashboard-spring-boot-starter-reactive:check \
  -Pxtream.backend.build.checkstyle.enabled=true \
  -Pxtream.backend.build.errorprone.enabled=true
```

## 前端验证

在 `ext/jt/jt-808-server-dashboard-ui` 执行。Node.js 22 下，10 个单测、4 个 Chrome 浏览器回归以及 TypeScript 和 Vite 生产构建均通过。新增测试文件通过 ESLint 和 Prettier 检查。浏览器测试在本机启动 Vite，使用受控的 HTTP 和 SSE 响应。

```sh
pnpm test
JT808_TEST_BROWSER_CHANNEL=chrome pnpm test:browser
pnpm build
```

没有安装 Chrome 时，可先运行 `pnpm exec playwright install chromium`，再用 `pnpm test:browser` 启动 Playwright 管理的 Chromium。

## 规格与差异检查

```sh
openspec validate expand-jt808-regression-tests --strict
openspec validate --specs --strict
git diff --check
```

## 附件 TCP 与控制台生产部署

- 附件 TCP 新增 3 个用例。附件标识、长度字段和正文跨多次读取时，收齐后才输出原始帧。连续送入指令、附件及指令帧时保持顺序，半帧断连时入站缓冲区的引用计数归零。
- 生产部署新增 2 个浏览器场景，分别启动 WebFlux（Reactor Netty）和 Servlet（Tomcat）。浏览器直访并刷新 `/dashboard-ui/sessions/instruction`，检查 HTML、会话页异步 JavaScript、版本化的 `server-info` 和会话列表 API，同时确认实际部署通知与空会话列表渲染成功。前端和后端使用当前固定的 `/dashboard-ui/` 资源路径。
- JT/T 808 服务模块 393 个测试、控制台后端 28 个测试，另有 2 个生产部署场景，均通过。Checkstyle、Error Prone、许可证检查、前端生产构建、10 个前端单测及 4 个原有浏览器用例通过。新增浏览器脚本通过 ESLint 和 Prettier 检查。

在仓库根目录执行以下命令。环境需提供 JDK 21、Node.js、pnpm 和浏览器。本地验证使用 Chrome，也可安装 Playwright 的 Chromium 后省略 `JT808_TEST_BROWSER_CHANNEL`。

```sh
JT808_TEST_BROWSER_CHANNEL=chrome mise exec -- ./gradlew \
  :ext:jt:jt-808-server-spring-boot-starter-reactive:check \
  :ext:jt:jt-808-server-dashboard-spring-boot-starter-reactive:check \
  :ext:jt:jt-808-server-dashboard-spring-boot-starter-reactive:dashboardDeploymentTest \
  -Pxtream.frontend.build.jt-808-server-dashboard-ui.enabled=true \
  -Pxtream.backend.build.checkstyle.enabled=true \
  -Pxtream.backend.build.errorprone.enabled=true
```

## 首页指标流与自定义加解密

- 首页新增 2 个浏览器用例。断流进入重连，达到 15 秒采样超时时保留最后有效采样与趋势，重连后追加新采样。页面隐藏时中止连接，恢复可见时即使连续收到可见性事件也只新建一条连接。
- 自定义加解密新增 3 个 Java 用例。入站用例覆盖含转义字节和无转义字节的固定报文。处理器消费旧正文并返回两字节明文后，修复前报文头仍记录三字节，修复后按原报文头长度与新正文长度比较并正确更新。出站用例校验替换正文后的固定报文及转义。三个用例还检查旧引用的交接和新缓冲区的释放。
- 复用上文两模块 `check` 和 `dashboardDeploymentTest` 命令，在本地加 `--offline` 执行。服务模块 396 个测试、控制台后端 28 个测试及 2 个生产部署场景均通过。Checkstyle、Error Prone 和许可证检查通过。
- 前端 10 个单测、6 个 Chrome 浏览器用例和生产构建均通过。新增浏览器脚本通过 ESLint 和 Prettier 检查。当前变更和 22 项主规格通过严格校验。

## 指令 UDP 主动下发

- 新增 1 个回环集成用例。两个 JT/T 808 2019 终端绑定独立的回环端口并发送心跳。每个端口收到服务端发出的 `0x8201` 后，分别核对数据报来源、终端 ID、校验和与下行流水号。第二个终端先发 `0x0201`，对应调用完成时第一个调用仍在等待。第一个终端随后回复，两个调用均获得匹配各自流水号及纬度的正文。
- `Jt808ServerContextLifecycleTest` 的 8 个定向用例通过。服务模块的 397 个测试全部通过，Checkstyle、Error Prone 和许可证检查通过。当前变更和 22 项主规格通过严格校验。

```sh
mise exec -- ./gradlew --offline \
  :ext:jt:jt-808-server-spring-boot-starter-reactive:check \
  -Pxtream.backend.build.checkstyle.enabled=true \
  -Pxtream.backend.build.errorprone.enabled=true
```

## 报文调试结果归属

- 新增 1 个浏览器用例。在拦截的终端心跳解码请求返回前，切换到平台通用应答实体和编码模式。解码成功结果的标题和 `Trace` 仍对应终端心跳。随后通过编码接口返回失败 `Trace`，页面显示新实体的失败标题和具体诊断，同时保留先前的解码标题和 `Trace`。
- 用例按操作顺序放行接口响应，浏览器测试启动的 Vite 使用 15 秒 HTTP 请求超时，为应用切换表单留出时间。
- 定向用例、10 个前端单测、7 个 Chrome 浏览器用例和生产构建通过。修改的浏览器脚本通过 ESLint 和 Prettier 检查。当前变更和 22 项主规格通过严格校验。前端验证命令见上文。

## 热力图开关与刷新

- 生产部署在 WebFlux 和 Servlet 中分别测试开关开启、关闭，合计 4 个场景，同时保留会话子页直访与刷新的检查。开启时，`server-info` 返回 `true`，首页收到含 168 个小时格子的真实快照，并在两张图中各渲染 168 个格子。关闭时，`server-info` 返回 `false`，首页没有热力图区或历史查询请求，直接调用历史接口返回 `404`。
- 新增 1 个浏览器用例。首次加载成功后，手动刷新收到 `500`，两张图保留原请求数和在线会话峰值并显示失败提示。再次刷新成功后，两张图都显示新值，失败提示消失。整个过程发出 3 次历史查询。
- 控制台后端 28 个测试、4 个生产部署场景、10 个前端单测、8 个 Chrome 浏览器用例及生产构建通过。Checkstyle、Error Prone、许可证检查、两份浏览器脚本的 ESLint 和 Prettier 检查通过。当前变更和 22 项主规格通过严格校验。

在仓库根目录执行控制台后端检查和生产部署测试。前端验证命令见上文。

```sh
JT808_TEST_BROWSER_CHANNEL=chrome npm_config_offline=true mise exec -- ./gradlew --offline \
  :ext:jt:jt-808-server-dashboard-spring-boot-starter-reactive:check \
  :ext:jt:jt-808-server-dashboard-spring-boot-starter-reactive:dashboardDeploymentTest \
  -Pxtream.frontend.build.jt-808-server-dashboard-ui.enabled=true \
  -Pxtream.backend.build.checkstyle.enabled=true \
  -Pxtream.backend.build.errorprone.enabled=true
```

## 链路监控真实 SSE

- 在现有生产部署测试的热力图关闭场景中，WebFlux 和 Servlet 各执行一次链路监控回归。两个 TCP 客户端通过临时回环端口发送合法的 JT/T 808 `0x0002` 心跳。浏览器从指令会话页监听目标终端，在另一台终端的心跳已被服务端处理后，只收到目标终端的一条「收到请求」事件，消息 ID 和 HEX 均匹配。
- 点击「停止监听」后，页面进入「已停止」状态，真实订阅列表移除该订阅 ID。等待释放期间继续发送目标终端的心跳，让 Servlet 有机会在写入 SSE 时检测到断开。
- 控制台后端 28 个测试、4 个生产部署场景（其中 2 个覆盖真实 SSE）、10 个前端单测及 8 个 Chrome 浏览器回归均通过。Checkstyle、Error Prone、许可证检查及部署脚本的 ESLint 和 Prettier 检查通过。当前变更和 22 项主规格通过严格校验。复用上文的前端测试和控制台部署验证命令。

## 指令 TCP 乱序分包

- 新增 1 个本机 TCP 回环用例。客户端先发送 `0x0302` 的第 2 包，再发送同连接心跳。心跳完成时，提问应答处理器仍未执行。补发第 1 包后，通过另一次心跳确认请求处理完毕，处理器只执行一次，解码得到提问流水号 `0x1234` 和答案 ID `0x56`。
- 客户端接收的 `0x8001` 完整帧与固定字节匹配，应答正文引用第 1 包的流水号 `0x002A`。第 2 包的流水号为 `0x002B`。
- `Jt808ServerContextLifecycleTest` 的 9 个定向用例通过。使用上文的 JT/T 808 服务模块检查命令，398 个测试以及 Checkstyle、Error Prone 和许可证检查均通过。当前变更和 22 项主规格通过严格校验。

## 下行编码引用释放

- 新增转义结果分配失败用例。修复前，注入的异常向调用方传播，但原包的引用计数仍为 2，正文和两个转义替换组件各为 1。修复后，转义结果组装成功才交出输入引用。分配失败时，转义器释放未交接的切片和替换组件，编码器释放输入引用，测试中的四个引用计数全部归零。
- 新增帧尾分隔符分配失败的两个用例，分别覆盖原样返回报文和返回新转义缓冲区。两种情况下，原异常均向调用方传播，转义结果、原包、正文和帧首分隔符的引用均释放。
- 加强原有单帧、分包及后续分包加密失败用例。调用方额外保留一份正文引用，释放返回帧或收到异常后，引用计数为 1，仍可读取原正文。
- 编码器和转义器的 12 个定向用例全部通过。JT/T 808 服务模块 402 个测试及控制台后端 28 个常规测试全部通过。服务模块的 Checkstyle、Error Prone 和许可证检查通过。当前变更和 22 项主规格通过严格校验，`git diff --check` 通过。

## 转义与校验和的缓冲区边界

- 新增 8 个定向场景。修复前有 7 个失败，覆盖非零读索引的收发转义、两种容量下的末尾 `0x7D`、反转义结果分配失败及校验和改变读索引。
- 修复后，收发转义只处理可读区间。末尾单独的 `0x7D` 在两种容量下均抛出 `Jt808MessageEscapeException`，既有 `7D 22` 用例继续通过。反转义结果分配失败时，原异常向外传播，切片与替换组件均释放，调用方持有的原始报文引用计数仍为 1。校验和数值及读写索引正确，读标记仍可复位。
- 字节处理器、响应编码器和请求解码器的 23 个定向用例通过。JT/T 808 服务模块 410 个测试和控制台后端 28 个常规测试全部通过。两个模块的 Checkstyle、Error Prone 和许可证检查通过，当前变更和 22 项主规格通过 OpenSpec 严格校验，`git diff --check` 通过。
