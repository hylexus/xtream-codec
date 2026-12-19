---
article: false
icon: rocket
tag:
  - JT/T 808
---

# 带存储示例（Compose）

准备 Docker Compose 2.23.1 或更高版本。在空目录将下面的代码块完整保存为 `compose.yaml`。建表 SQL 已内嵌，首次启动会初始化 MySQL 和 RustFS，无需下载源码或安装 Java。

示例凭据仅供本地使用。HTTP 和存储端口只对本机开放，终端 TCP、UDP 端口对宿主机网络开放，请在可信网络中运行。

## 复制 compose.yaml

@[code yaml](@project/quick-start/jt/jt-808-server-quick-start-with-storage/compose.yaml)

## 选择应用

推荐在同一目录新建 `.env`，写入一行。这样启动和关闭都能选中同一套服务。

```dotenv
COMPOSE_PROFILES=blocking
```

| `COMPOSE_PROFILES` | 执行 `docker compose up -d` 的效果 |
| --- | --- |
| `blocking` | MySQL、RustFS 和阻塞版服务端（Spring MVC + JDBC） |
| `nonblocking` | MySQL、RustFS 和非阻塞版服务端（WebFlux + R2DBC） |
| 留空或没有 `.env` | 仅启动 MySQL 和 RustFS，适合从 IDE 启动应用 |

```sh
docker compose up -d
docker compose ps
```

等应用就绪后打开[示例首页](http://localhost:8888/)或 [Dashboard](http://localhost:8888/dashboard-ui/)。
切换时先执行 `docker compose down`，再修改 `.env` 并重新启动。两版共用端口和数据卷，一次只选一个。关闭时不加 `-v` 即可保留报文和附件。

**只想保存一份 YAML** 也可以跳过 `.env`，直接执行 `docker compose up -d server-blocking` 或 `docker compose up -d server-nonblocking`。这种用法结束时执行 `docker compose --profile "*" down`，确保同时移除应用和中间件。

## 模拟终端（可选）

没有真实设备时，可以把下面的代码保存为同目录下的 `demo.py`，使用 Python 3.8 或更高版本执行。

::: details 复制 demo.py

@[code python](@project/quick-start/jt/jt-808-server-quick-start-with-storage/demo.py)

:::

```sh
python3 demo.py
python3 demo.py --attachment
```

看到 `0x8001` 应答后，在[请求日志](http://localhost:8888/#/trace-log)查看心跳。看到 `0x9212` 上传完成后，在[报警附件](http://localhost:8888/#/alarm-info)预览图片。
