---
icon: gauge
article: false
---

# 接入Dashboard

::: tip

如果你不需要该组件，可以跳过本节。

:::

## 引入依赖

::: tip 提示

`jt-808-server-dashboard-spring-boot-starter-reactive` 中已经间接依赖了 `jt-808-server-spring-boot-starter-reactive`。

当然，两个依赖同时引入也没关系，版本不冲突即可。

:::

::: tabs#starter

@tab Maven

```xml

<dependency>
    <groupId>io.github.hylexus.xtream</groupId>
    <artifactId>jt-808-server-dashboard-spring-boot-starter-reactive</artifactId>
    <version>0.10.0</version>
</dependency>
```

@tab Gradle

```groovy

api("io.github.hylexus.xtream:jt-808-server-dashboard-spring-boot-starter-reactive:0.10.0")
```

:::

## 配置项

```yaml
server:
  ## 这个是 Dashboard 的 Web 端口( WebFlux/SpringMVC 的 HTTP 配置)
  port: 8888
jt808-server:
  ## ... 省略其他配置 ...
  features:
    dashboard:
      ### 是否启用 Dashboard
      enabled: true
      # 将 `/` 重定向(307) 到 `/dashboard-ui/`
      redirect-root-to-base-path: true
      # 将 `base-path` 开头的 404 请求转发到 `index.html`
      # 如果不开启这个配置，刷新 dashboard 页面时会出现404(也就是说只能刷新 `base-path` 根路由，其他子路由刷新会是 404)
      forward-not-found-to-index: true
      # 可选的部署通知，在控制台各业务页面顶部显示
      # notice:
      #   status: warning
      #   title: "开发演示环境"
      #   content: "当前部署仅用于开发调试和演示，请勿用于生产环境。"
      # 首页按小时汇总请求数和在线会话峰值，默认关闭
      metrics-heatmap:
        enabled: false
```

将 `jt808-server.features.dashboard.metrics-heatmap.enabled` 设为 `true` 后重启服务，首页会显示活动热力图。每个实例在内存中保留最近 168 个按 UTC+08:00 自然小时划分的时段，包含当前小时。历史从本次启动后开始积累。

后台定时读取解码成功的请求累计数，以相邻两次读数之差估算每小时请求数。跨整点的这段增量归到上一小时。在线会话峰值是每 5 秒采到的在线会话总数在该小时内的最大值。没有采到数据的时段会显示「无数据」。

在 `jt808-server.features.dashboard.notice` 下填写 `title`（标题）或 `content`（正文）并重启服务，控制台会在各业务页面顶部显示通知。两项都省略或留空时，页面不显示通知。用户关闭通知后，可以继续浏览其他页面，刷新时会重新显示。

`status` 可选 `default`、`accent`、`success`、`warning` 或 `danger`。省略、留空或填写其他值时使用 `accent`。

## 访问

使用浏览器访问 [http://localhost:8888/dashboard-ui/](http://localhost:8888/dashboard-ui/) 就可以看到效果。
