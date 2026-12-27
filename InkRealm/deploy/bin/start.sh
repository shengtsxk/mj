#!/bin/bash
# 云昭·曦月联机服务器 · 前台启动（适合手动运行 / 容器 / 调试；生产环境推荐 install-systemd.sh）
set -e
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"
JAVA=""
if [ -x "$ROOT/runtime/bin/java" ]; then JAVA="$ROOT/runtime/bin/java"
elif [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then JAVA="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1; then JAVA="$(command -v java)"
fi
if [ -z "$JAVA" ]; then echo "[错误] 未找到 Java 17+，请安装 JDK/JRE 17 或使用自带 runtime/ 的完整发行包"; exit 1; fi
exec "$JAVA" -Xms256m -Xmx"${INKREALM_SERVER_MEM:-1G}" -Dfile.encoding=UTF-8 \
  -jar "$ROOT/InkServer.jar" --config "$ROOT/deploy/conf/server.properties" "$@"
