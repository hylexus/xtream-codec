## Context

控制台根路由已经请求 `server-info`，各业务页面共用同一个布局。该响应的 `dashboardFeatures` 已承载服务端控制的页面功能。

## Goals / Non-Goals

- 以现有启动配置和接口下发一条部署级纯文本通知，并在共用布局中呈现。
- 范围限定为一条随部署配置的通知。

## Decisions

- 在 `jt808-server.features.dashboard.notice` 下使用可选的 `status`、`title` 和 `content` 分别配置样式、标题和正文。标题和正文独立去除首尾空白，空内容通过缺省字段表达。
- 标题或正文存在时，在 `dashboardFeatures.notice` 返回 `status`、`title` 和 `content`。样式支持 HeroUI 的 `default`、`accent`、`success`、`warning` 或 `danger`。样式缺省、留空或无法识别时使用 `accent`。
- 共用布局复用根路由已经取得的数据，在页头下方、业务内容之前渲染 HeroUI `Alert` 与 `CloseButton`。标题和正文同时存在时，分别使用 `Alert.Title` 和 `Alert.Description`。只有一项时使用紧凑的单行布局，长文案仍可换行。关闭按钮使用界面语言，部署文案沿用配置原文。
- 共用布局按标题、正文和生效的样式记录已关闭的通知。切换页面或语言时共用这份状态，刷新后重新读取服务配置。

## Risks / Trade-offs

- 独立的错误页可能无法取得有效的 `server-info`。通知的展示范围是正常使用共用布局的业务页面。

## Migration Plan

部署更新后的服务与控制台。需要通知时填写标题或正文并重启服务，两项都清空后重启即可撤下通知。
