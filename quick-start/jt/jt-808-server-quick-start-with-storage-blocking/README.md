# JT/T 808 带存储示例 · 阻塞版

Spring MVC + MyBatis-MP + MySQL Connector/J + S3Client。报文订阅者在虚拟线程上执行 JDBC 写入。

## 启动

先按[共用指南](../jt-808-server-quick-start-with-storage/README.md)准备 MySQL 和 RustFS，再运行 [Jt808ServerQuickStartWithStorageBlockingApp](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/Jt808ServerQuickStartWithStorageBlockingApp.java)。[application.yaml](src/main/resources/application.yaml) 已包含本机默认配置。

也可以在仓库根目录执行以下命令。使用 JDK 21，运行前先停掉另一个版本。

```sh
(cd quick-start/jt/jt-808-server-quick-start-with-storage && docker compose up -d --wait mysql rustfs)
./gradlew :quick-start:jt:jt-808-server-quick-start-with-storage-blocking:bootRun
```

另开终端，在 `quick-start/jt/jt-808-server-quick-start-with-storage` 执行 `python3 demo.py` 和 `python3 demo.py --attachment`。完整 Docker 部署、心跳 HEX、MySQL 核对、真机地址和旧版迁移见[共用指南](../jt-808-server-quick-start-with-storage/README.md)。

## 对照源码

1. 从[心跳、注册与鉴权](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/handler/Jt808QuickStartRequestHandler.java)开始，沿[生命周期监听](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/pubsub/EventBasedJt808RequestLifecycleListener.java)和[订阅者](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/pubsub/Jt808TraceLogSubscriber.java)查看[报文入库](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/service/TraceLogService.java)。
2. 从[查询接口](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/controller/DemoQueryController.java)进入 [Mapper](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/mapper/) 和 [MyBatis XML](src/main/resources/mapper/)，核对请求与响应的关联。
3. 查看[定位报警下发](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/service/LocationService.java)和[查询终端参数](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/controller/DemoCommandController.java)。
4. 跟踪[附件协议](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/handler/AttachmentFileHandler.java)、[分片写入和完成应答](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/service/AttachmentFileService.java)、[对象上传](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/service/ObjectStorageService.java)、[保存元数据](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/service/AttachmentInfoService.java)和[同源预览](src/main/java/io/github/hylexus/xtream/quickstart/ext/jt808/withstorage/blocking/controller/AttachmentPreviewController.java)。

## 前端开发与打包

默认源码构建关闭前端。后端启动后，在仓库根目录另开终端运行以下命令。Vite 将查询、预览及 Dashboard 请求转发到本机 8888，使用终端输出的开发地址访问。

```sh
cd quick-start/jt/jt-808-server-quick-start-with-storage-ui
pnpm install --frozen-lockfile
pnpm dev
```

要在 JAR 中包含首页和 Dashboard，在仓库根目录显式开启两个前端构建开关。停掉先前的应用，再启动 JAR，打开 [首页](http://localhost:8888/)。

```sh
./gradlew -Pxtream.frontend.build.jt-808-server-dashboard-ui.enabled=true \
  -Pxtream.frontend.build.jt-808-server-quick-start-with-storage-ui.enabled=true \
  -Pxtream.backend.build.debug-module-fatjar.enabled=true \
  :quick-start:jt:jt-808-server-quick-start-with-storage-blocking:bootJar
java -jar quick-start/jt/jt-808-server-quick-start-with-storage-blocking/build/libs/jt-808-server-quick-start-with-storage-blocking.jar
```
