# Proposal

## Why

独立附件示例以终端为单位让上传登记过期，后续文件可能随旧登记一起失效。非阻塞版在附件完成步骤报错时仍可能回复上传成功。

## What Changes

- 两版统一按终端号和文件名登记附件，各自按空闲时间过期，成功后移除该文件的登记。
- 完成步骤失败时保留登记，跳过 `0x9212` 成功应答。
- 对齐带存储示例的登记、开始、分片写入及完成校验流程。独立示例将组装完整的附件保留在本地。

## Capabilities

### New Capabilities

- `jt808-attachment-quickstarts` 描述两个独立附件示例的附件登记和完成应答。

### Modified Capabilities

## Impact

涉及独立附件的 blocking 和 nonblocking 两个示例及苏标文档。完成步骤直接保留本地成品，移除远端上传占位代码。
