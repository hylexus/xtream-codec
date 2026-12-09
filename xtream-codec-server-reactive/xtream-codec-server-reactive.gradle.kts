dependencies {

    api(project(":xtream-codec-core"))
    api("io.netty:netty-buffer")
    api("io.projectreactor.netty:reactor-netty-core")
    api("org.springframework.boot:spring-boot-starter-logging"){
        exclude(group = "org.apache.logging.log4j")
        exclude(module = "jul-to-slf4j")
    }

    compileOnly("io.projectreactor:reactor-core-micrometer")
    compileOnly("com.lmax:disruptor")
    testImplementation("io.projectreactor:reactor-core-micrometer")
    testImplementation("org.mockito:mockito-core")
    testRuntimeOnly("com.lmax:disruptor")

}
