FROM m.daocloud.io/docker.io/library/eclipse-temurin:21-jre
LABEL authors="hylexus"

WORKDIR /app/

ARG JAR_FILE=build/libs/jt-808-server-quick-start-with-storage-nonblocking.jar
COPY ${JAR_FILE} app.jar

ENV TZ=Asia/Shanghai
EXPOSE 8888 3927 3824 3721/udp 3618/udp
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
