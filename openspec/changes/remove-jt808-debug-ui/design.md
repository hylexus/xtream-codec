# 设计

## 构建与静态资源

移除旧前端目录、Java 调试模块的前端构建插件配置及对应 Gradle 属性。Java 调试模块继续依赖 Dashboard starter，Dashboard 仍通过自己的构建任务准备静态资源。本地旧构建写入 Java 调试模块 `src/main/resources/static/` 的文件需要移出，否则 Gradle 仍会把它们当作源资源打包。

许可核验和品牌导出清单移除旧项目。许可变更中尚未归档的规格按现有分发范围描述，已执行的验证记录保留原有范围。

## 编码请求

编码请求按 `bodyClass` 查找已登记的实体，再将 `bodyData` 转换为实体对象。移除 `dataField` 特例后，原请求走同一查找流程，复用 `XtreamBadRequestException`。动态字段编辑和编码由 Codec Studio 提供，其底层 `DataField` 类型独立于该 HTTP 请求分支。
