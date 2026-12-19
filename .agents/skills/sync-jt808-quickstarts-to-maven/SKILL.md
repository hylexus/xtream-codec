---
name: sync-jt808-quickstarts-to-maven
description: 将本仓库 quick-start/jt 下的 JT/T 808 Quick Start 单向同步到 iotplanet/jt-808-quick-start Maven 仓库。用于补齐 Maven 示例、同步指定模块或更新 Maven 版依赖与运行说明。
---

# 同步 JT/T 808 Quick Start 到 Maven

源仓库负责 Java 示例、协议配置和测试。Maven 仓库负责 POM、构建接线和 Maven 运行说明，默认使用源仓库旁的 `../jt-808-quick-start`，也可使用用户指定的工作树。同步范围按用户请求选择。请求同步全部 JT/T 808 示例时，包含基础服务端、Dashboard、两个独立附件版、两个带存储版，以及适用的共用 Compose、演示脚本和存储版前端。JT/T 1078 目录不在范围内。

1. 确认两个仓库根目录和工作区状态，读取各自适用的 `AGENTS.md`。默认对照当前源工作树，记录 HEAD 及与同步相关的未提交修改。用户指定分支、标签或提交时，从该版本读取。保留目标中已有的暂存和未暂存修改。目标在工作区外时，通过工具的权限流程获得实际写入所需的权限。
2. 运行以下只读预检。它从本地源码发现 Java 模块，并逐项列出 Java、资源和测试文件的新增、修改及目标独有项。通过重复传入 `--module 模块名` 可缩小范围，`--target 路径` 可指定目标。预检不写入文件。根据报告查看相关差异，识别目标的 Maven 专属变体和旧逻辑后再编辑。

   ```sh
   python3 .agents/skills/sync-jt808-quickstarts-to-maven/scripts/plan_sync.py
   ```

3. 同名模块同步到 Maven 仓库根目录下的同名目录。按相对路径同步 `src/main/java`、`src/main/resources`、`src/test/java` 和 `src/test/resources`，保留 Java 包名。参考 Git 历史清理上游已删除的类、Mapper 和 Profile，目标独有项须先核对用途。POM、README 和 Dockerfile 按目标构建方式调整。构建产物、IDE 文件、个人 `.env`、仓库配置和凭据不复制。依赖映射、前端及容器接线见 [Maven 适配指南](references/maven-port.md)。
4. 用目标仓库的 JDK 和 Maven 验证变更。优先沿用现有独立 POM 布局，从目标根目录逐模块执行 `mvn -f 模块名/pom.xml clean verify`。确认 JUnit 5 测试实际运行和可执行 JAR 能启动。新增模块或修改了启动配置时，按适用范围验证心跳、附件或 HTTP 入口。更新了 Compose 或 UI 时，按适配指南检查。对照两个仓库的差异并运行 `git diff --check`。

交付时说明同步的源版本、目标路径和模块、沿用的 Maven 适配及实际测试结果。若源码使用的依赖尚未发布，区分本地验证与用户能否从远端仓库直接构建。只有用户明确要求时才提交、推送或发布。
