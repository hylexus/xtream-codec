#!/usr/bin/env sh
set -eu

if [ "$#" -ne 0 ]; then
    echo "用法: $0（不接受参数，直接执行会推送两个应用的镜像）" >&2
    exit 2
fi

cd "$(dirname "$0")/../../.."
version=$(sed -n 's/^projectVersion=//p' gradle.properties)
: "${version:?请在 gradle.properties 中设置 projectVersion}"
prefix=${JT808_IMAGE_PREFIX:-registry.cn-hangzhou.aliyuncs.com/xtream-codec}
base=jt-808-server-quick-start-with-storage

if [ "$(grep -Fc "\${JT808_IMAGE_TAG:-$version}" "quick-start/jt/$base/compose.yaml")" -ne 2 ]; then
    echo "请先将 compose.yaml 中两个应用的默认镜像版本更新为 $version" >&2
    exit 1
fi

./gradlew -Pxtream.frontend.build.jt-808-server-dashboard-ui.enabled=true \
    -Pxtream.frontend.build.jt-808-server-quick-start-with-storage-ui.enabled=true \
    -Pxtream.backend.build.debug-module-fatjar.enabled=true \
    ":quick-start:jt:$base-blocking:bootJar" \
    ":quick-start:jt:$base-nonblocking:bootJar"

for mode in blocking nonblocking; do
    module="$base-$mode"
    # 阿里云仓库拒绝默认构建证明中的 application/vnd.oci.empty.v1+json。
    docker buildx build --platform linux/amd64,linux/arm64 \
        --provenance=false \
        --tag "$prefix/${module}:$version" \
        --tag "$prefix/${module}:latest" \
        --file "quick-start/jt/$module/docker/Dockerfile" \
        --push "quick-start/jt/$module"
done
