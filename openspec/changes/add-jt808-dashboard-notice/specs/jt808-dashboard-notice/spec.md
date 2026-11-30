## Purpose

让 JT/T 808 控制台的部署者在各业务页面显示一条公共通知，以便用户了解当前环境的用途及需要注意的事项，并允许用户在阅读后关闭通知。

## ADDED Requirements

### Requirement: 通过服务信息提供部署通知

服务端 SHALL 读取 `jt808-server.features.dashboard.notice` 下可选的字符串配置 `status`、`title` 和 `content`。标题与正文 SHALL 分别去除首尾空白。有非空标题或正文时，`GET /dashboard-api/jt808/v1/server-info` SHALL 在 `dashboardFeatures.notice` 对象中返回非空的 `title` 或 `content`，以及 `default`、`accent`、`success`、`warning` 或 `danger` 之一作为 `status`。

#### Scenario: 已配置非空通知

- **WHEN** 服务配置标题或正文，并指定一种有效的通知样式
- **THEN** `server-info` 返回配置的非空文案、生效的样式及原有的服务信息

#### Scenario: 未配置有效样式

- **WHEN** 服务配置了非空标题或正文，且样式缺省、空白或无法识别
- **THEN** `server-info` 返回 `dashboardFeatures.notice.status` 为 `accent`

#### Scenario: 缺省或空白通知

- **WHEN** 标题和正文均未配置或只包含空白字符
- **THEN** 服务信息中省略 `dashboardFeatures.notice`

### Requirement: 在共用布局显示并关闭通知

控制台 SHALL 在采用共用布局的页面中，于页头下方以对应状态的 HeroUI `Alert` 展示非空通知及可通过键盘操作的关闭按钮。部署文案 SHALL 作为纯文本保留内容和换行，关闭按钮 SHALL 随界面语言更新。

#### Scenario: 直接进入任一业务页面

- **WHEN** 页面获得非空通知
- **THEN** 业务内容上方显示一条通知，有标题和正文时分开显示，长文案按可用宽度换行
- **AND** 前端复用已有的服务信息响应

#### Scenario: 只收到标题或正文

- **WHEN** 服务信息仅包含非空标题或非空正文
- **THEN** 通知以收到的样式显示单段文字

#### Scenario: 后端没有返回通知

- **WHEN** 服务信息中没有 `dashboardFeatures.notice`
- **THEN** 页面内容上方不显示通知，也不预留通知空间

#### Scenario: 关闭后继续浏览

- **WHEN** 用户关闭当前通知并切换业务页面或界面语言
- **THEN** 标题、正文和样式均相同的通知继续保持关闭
- **AND** 重新打开或刷新控制台后，页面按收到的服务信息重新显示通知
