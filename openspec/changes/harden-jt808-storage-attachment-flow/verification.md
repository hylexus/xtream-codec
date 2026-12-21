# 验证记录

2026-12-21 在 macOS 主机（`arm64`）上验证。使用 JDK 21.0.13、Gradle Wrapper 9.9.4、Docker 29.10.2、Compose 5.8.1，镜像为 `mysql:9.7.2` 和 `rustfs/rustfs:1.0.7`。应用以 `bootRun` 在宿主机运行，连接容器里的 MySQL 和 RustFS。

## 单元测试和静态检查

```sh
b=:quick-start:jt:jt-808-server-quick-start-with-storage-blocking
n=:quick-start:jt:jt-808-server-quick-start-with-storage-nonblocking
./gradlew "${b}:test" "${n}:test"
./gradlew --continue -Pxtream.backend.build.checkstyle.enabled=true \
  -Pxtream.backend.build.errorprone.enabled=true \
  -Pxtream.backend.build.license-checker.enabled=true \
  "${b}:check" "${b}:checkLicenses" "${n}:check" "${n}:checkLicenses"
```

两个模块各有 `AttachmentFileTest` 11 个、`LocationMessageHandlerTest` 4 个、`EventBasedJt808RequestLifecycleListenerTest` 2 个用例，全部通过。静态检查退出码为 0。`StorageQueryTest` 需要设置 `JT808_STORAGE_IT=true`，本次未运行。

## 容器环境下的端到端验证

```sh
cd quick-start/jt/jt-808-server-quick-start-with-storage
docker compose up -d --wait mysql rustfs
./gradlew "${b}:bootRun"   # 验证完成后换成 "${n}:bootRun" 重复一次
```

用 Python 脚本模拟终端，复用 `demo.py` 的帧编解码。每个场景把 3000 字节随机数据分成 3 片上传，故意不发中间或末尾的一片。

| 场景 | 步骤和结果（阻塞版、非阻塞版相同） |
| --- | --- |
| TCP 缺片 | 缺 `[1000, 2000)` 时发 `0x1212`，收到 `0x9212`：`result=1`、`count=1`、列表 `[(1000, 1000)]`。补传该片后再发 `0x1212`，收到 `result=0`。再次重发 `0x1212` 仍收到 `result=0`。列表中该文件只有 1 条记录，预览内容与原文件一致 |
| UDP 缺片 | 同上，通过附件 UDP 端口 3618 完成 |
| UDP 连发 | 发完分片后不等待立刻发 `0x1212`，缺 `[2000, 3000)`。结果同上 |
| 正常上传 | `demo.py --attachment` 收到 `0x9212` 完成，预览内容和 Range 读取通过 |
| 报警去重 | 同一报警标识的 `0x0200` 连发两次：第一次收到 `0x9208` 和 `0x8001`，第二次只收到 `0x8001` |
| 报文日志 | `jt_808_request_trace_log` 中没有 `message_id=808650596`（`0x30316364`）的记录，`0x0002`、`0x0200`、`0x1210`、`0x1211`、`0x1212` 均有记录 |

两版共新增 8 条附件记录，没有重复。非阻塞版日志中仅有一条与本次改动无关的 ERROR：macOS 上找不到 Netty DNS 本地库。验证结束后停止应用并执行 `docker compose --profile "*" down`，保留数据卷。

## 未验证项

- 没有构建本地镜像，也没有用预构建镜像启动，应用均在宿主机运行。
- 没有验证 `0x1210` 登记过期后临时文件被自动删除的耗时，该行为只有单测覆盖，单测用重新登记触发移除监听器。
- 没有执行 `docs/` 下的 `pnpm docs:build`，本次没有改动被 VuePress 引用的源码片段。
