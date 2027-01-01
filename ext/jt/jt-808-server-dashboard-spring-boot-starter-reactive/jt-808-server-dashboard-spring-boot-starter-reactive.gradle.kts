import io.github.hylexus.xtream.codec.gradle.utils.XtreamConfig.xtreamConfig

plugins {
    id("xtream-codec-frontend-build-plugin")
}

dependencies {

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    api(project(":xtream-codec-base"))
    api(project(":ext:jt:jt-808-server-spring-boot-starter-reactive"))

    api("org.springframework.boot:spring-boot-starter-webflux")
    api("org.springframework.boot:spring-boot-starter-validation")

    compileOnly("org.springframework.boot:spring-boot-starter-web")
    compileOnly("org.springframework.boot:spring-boot-starter-actuator")
    // runtime

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("io.micrometer:micrometer-core")
    testImplementation("org.mockito:mockito-core")
    testRuntimeOnly("org.springframework.boot:spring-boot-starter-web")
}

val dashboardResourcePath = "static/dashboard/808"
val buildDashboardUi = xtreamConfig.buildJt808DashboardUi
// ./gradlew clean build -P xtream.frontend.build.jt-808-server-dashboard-ui.enabled=true
xtreamCodecFrontendBuild {
    enabled.set(buildDashboardUi)
    group.set("jt808-dashboard-ui")
    description.set("jt808-dashboard-ui")
    frontendProjectDir.set(layout.projectDirectory.dir("../jt-808-server-dashboard-ui"))
    frontendBasePath.set("/dashboard-ui/")
    backendStaticDir.set(layout.projectDirectory.dir("src/main/resources/$dashboardResourcePath"))
    cleanBackendStaticDir.set(true)
//    commandLineConfigurer {
////        commandLine("wsl", "bash", "-c", "echo Hello")
////        commandLine("sh", "-c", "echo Hello111111111111111111")
//        commandLine(
//            "sh", "-c",
//            """
//            set -e
//            pnpm install --registry https://registry.npmmirror.com
//            pnpm run build --mode production
//            """.trimIndent()
//        )
//    }
}

if (buildDashboardUi) {
    // 即使 dist 没变，两次复制的目标目录也可能有残留文件。
    tasks.named("copyFrontendDist") {
        outputs.upToDateWhen { false }
    }
    tasks.processResources {
        outputs.upToDateWhen { false }
        doFirst {
            project.delete(destinationDir.resolve(dashboardResourcePath))
        }
    }
}

tasks.test {
    // 部署测试依赖前端产物和浏览器，需开启控制台前端构建开关并显式运行 dashboardDeploymentTest。
    exclude("**/Jt808DashboardDeploymentTest.class")
}

tasks.register<Test>("dashboardDeploymentTest") {
    description = "验证 WebFlux 和 Servlet 控制台部署的生产页面与 API"
    group = "verification"
    useJUnitPlatform()
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    include("**/Jt808DashboardDeploymentTest.class")
    systemProperty("jt808.test.dashboard.ui", xtreamCodecFrontendBuild.frontendProjectDir.get().asFile.absolutePath)
    // 每次显式运行此任务都重新验证部署和浏览器链路，前端构建沿用自己的增量判断。
    outputs.upToDateWhen { false }
    doFirst {
        check(buildDashboardUi) {
            "请用 -Pxtream.frontend.build.jt-808-server-dashboard-ui.enabled=true 构建控制台前端"
        }
    }
}
