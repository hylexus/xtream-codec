# Proposal

## Why

两个独立附件示例是从带存储示例复制而来，带存储示例经审查发现的附件流程缺陷在独立示例中同样存在：UDP 附件通道的分片可能晚于 `0x1212` 到达而被误判为不完整，终端得不到任何应答；重发 `0x1211` 要么直接失败要么静默保留旧数据；保存成功后重发 `0x1212` 会重复改名/报错；登记过期或被替换时临时文件不会被删除。示例面向读者演示协议流程，这些缺陷会让读者学到错误的处理方式。

独立示例没有 MySQL 和报警下发逻辑，带存储修复中的报文日志排除和 `0x9208` 去重不适用。

## What Changes

- 缺少分片时，`0x1212` 的处理改为回复 `0x9212` 要求补传（`uploadResult=0x01`，附缺失区间的偏移量和长度）。终端补传后再发 `0x1212` 才生成本地成品。声明大小不符和写入出错仍不回复。
- 附件上传可重试：终端重发 `0x1211` 从头开始（截断临时文件、清空已记录分片和失败状态），保存成功后重发 `0x1212` 直接确认且不重复生成文件，同一附件同时到达多个 `0x1212` 只处理一个。
- 登记过期或被同名文件替换时删除磁盘上的 `.part` 临时文件。
- 两版（阻塞版、非阻塞版）行为保持一致，对齐带存储示例的登记、开始、分片写入及完成校验流程。
- 更新苏标文档中关于补传请求“示例未实现”的过时说明。

## Capabilities

### New Capabilities

### Modified Capabilities

- `jt808-attachment-quickstarts`：增加缺片补传和上传重试幂等的要求。该能力目前由尚未归档的 `align-jt808-attachment-quickstarts` 引入，归档顺序需先于本变更。

## Impact

- 仅涉及 `quick-start/jt/jt-808-attachment-server-quick-start-blocking` 和 `-nonblocking` 两个模块的 `AttachmentFileService{Blocking,Nonblocking}`、`AttachmentFileHandler{Blocking,NonBlocking}` 及其测试，以及 `docs/src/ext/jt/jt808/extension/jiangsu.md` 中的过时说明。
- 不涉及报文日志排除和报警下发去重（独立示例没有这些逻辑），不修改框架、协议编解码、Dashboard、带存储示例和前端。
- 不改变持久化结构：独立示例不使用数据库，仅在本地磁盘生成/删除临时文件。
