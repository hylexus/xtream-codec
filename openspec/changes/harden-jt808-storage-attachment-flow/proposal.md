# Proposal

## Why

对两个带存储的 JT/T 808 示例的审查发现，苏标附件流程在重试、乱序和重复上报时表现不可靠：UDP 附件通道的分片可能晚于 `0x1212` 到达而被误判为不完整，终端得不到任何应答；临时文件和重试都不幂等；附件内容被当作报文日志写入 MySQL；同一报警会重复下发 `0x9208`。示例面向读者演示协议流程，这些缺陷会让读者学到错误的处理方式。

## What Changes

- 缺少分片时，`0x1212` 的处理改为回复 `0x9212` 要求补传（`uploadResult=0x01`，附缺失区间的偏移量和长度）。终端补传后再发 `0x1212` 才保存。校验大小不符、写入出错和存储失败仍不回复。
- 附件上传可重试：终端重发 `0x1211` 从头开始，保存成功后重发 `0x1212` 直接确认且不重复入库，保存失败后可重发 `0x1212` 重试，同一附件同时到达多个 `0x1212` 只处理一个。
- 登记过期或被同名文件替换时删除磁盘上的临时文件。
- 苏标附件码流 `0x30316364` 不再写入请求报文日志。
- 同一终端的同一个报警只下发一次 `0x9208`，下发失败后允许补发。
- 两版（阻塞版、非阻塞版）行为保持一致。不修改框架：UDP 入站仍按数据报并发处理。

## Capabilities

### New Capabilities

### Modified Capabilities

- `jt808-storage-quickstarts`：增加缺片补传、上传重试幂等、临时文件清理、附件码流不入日志和报警下发去重的要求。该能力目前由尚未归档的 `simplify-jt808-storage-quickstarts` 引入，归档顺序需先于本变更。

## Impact

- 仅涉及 `quick-start/jt/jt-808-server-quick-start-with-storage-blocking` 和 `-nonblocking` 两个模块的 `AttachmentFileService`、`AttachmentFileHandler`、`LocationService`、`EventBasedJt808RequestLifecycleListener`、`Jt808EventPayloads` 及其测试，以及共用 README 的流程说明。
- 不修改框架 API、协议编解码、Dashboard、独立附件示例和前端。
- 不改变表结构。已有数据和镜像无需迁移。
