#!/usr/bin/env sh
set -eu

if [ "$#" -ne 1 ] || { [ "$1" != blocking ] && [ "$1" != nonblocking ]; }; then
    echo "用法: $0 blocking|nonblocking" >&2
    exit 2
fi

cd "$(dirname "$0")/../../.."
./gradlew -Pxtream.frontend.build.jt-808-server-dashboard-ui.enabled=true \
    -Pxtream.frontend.build.jt-808-server-quick-start-with-storage-ui.enabled=true \
    -Pxtream.backend.build.debug-module-fatjar.enabled=true \
    ":quick-start:jt:jt-808-server-quick-start-with-storage-$1:bootJar"

cd quick-start/jt/jt-808-server-quick-start-with-storage
docker compose -f compose.yaml -f compose.override.yaml build "server-$1"
