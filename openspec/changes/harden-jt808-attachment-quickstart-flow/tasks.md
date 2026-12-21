# Tasks

## 1. 附件流程的可靠性

- [x] 1.1 两版 `AttachmentFileService{Blocking,Nonblocking}` 增加"已完成"缓存、重复 `0x1211` 重置、保存中标志，使 `0x1211`、`0x1212` 可以重试且幂等。用单测覆盖重发开始消息、成功后重发完成消息、保存失败后重试。
- [x] 1.2 上传登记缓存在过期或被替换时删除 `.part` 临时文件，并配置调度器使过期不依赖后续读写。用单测覆盖重新登记后旧文件被删除。
- [x] 1.3 `finish` 返回缺失区间，处理器在缺片时回复 `0x9212` `uploadResult=0x01` 和补传列表（最多 255 项）。大小不符和写入出错仍不回复。覆盖缺片、多个缺口、补传后保存、超出上限的单测。

## 2. 验证和文档

- [x] 2.1 运行两个模块的测试、Checkstyle、Error Prone 和许可头检查，修正 `OverloadMethodsDeclarationOrder` 等静态检查问题。
- [x] 2.2 用 `bootRun` 分别启动两版应用，用模拟终端验证 TCP、UDP 和 UDP 连发的缺片补传、重发 `0x1212` 幂等，并核对重新登记时旧的 `.part` 临时文件被删除。
- [x] 2.3 更新苏标文档中关于补传请求"示例未实现"的过时说明，执行 `pnpm docs:build` 验证文档站点。
- [x] 2.4 执行 `openspec validate harden-jt808-attachment-quickstart-flow --strict`。
