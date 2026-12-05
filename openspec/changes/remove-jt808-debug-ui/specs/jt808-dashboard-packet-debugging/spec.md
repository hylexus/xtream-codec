# JT/T 808 Dashboard 报文调试

## Purpose

定义 JT/T 808 Dashboard 报文调试的实体编码与解码接口，让调用方可以查询可用实体、提交报文调试请求并处理无效实体参数。

## ADDED Requirements

### Requirement: Dashboard 报文调试使用已登记的实体类

JT/T 808 Dashboard SHALL 在 `/dashboard-api/jt808/v1/codec` 下提供 `codec-options`、`decode-with-entity` 和 `encode-with-entity`，供用户查询实体选项并按对应实体调试报文。实体编码 SHALL 仅接受已登记的 `bodyClass`。

#### Scenario: 按可用实体调试报文

- **WHEN** 用户选择已登记的实体类并提交有效的编码或解码请求
- **THEN** Dashboard 返回对应报文的编解码跟踪结果

#### Scenario: 提交旧动态字段编码请求

- **WHEN** 用户调用 `encode-with-entity` 并传入旧请求值 `bodyClass: "dataField"`
- **THEN** Dashboard 返回表示未知实体类的 HTTP 400 响应
