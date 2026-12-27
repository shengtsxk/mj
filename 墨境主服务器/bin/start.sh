#!/bin/bash
# 云昭·曦月主服务器 · 前台启动（Ctrl+C 停止；适合调试 / systemd / 容器）
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
JAVA=""
if [ -x "$ROOT/runtime/bin/java" ]; then JAVA="$ROOT/runtime/bin/java"
elif [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then JAVA="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1; then JAVA="$(command -v java)"
fi
if [ -z "$JAVA" ]; then echo "[错误] 未找到 Java 17+，请使用自带 runtime/ 的完整文件夹，或安装 JDK/JRE 17"; exit 1; fi
exec "$JAVA" -Xmx256m -Dfile.encoding=UTF-8 -Dinkrealm.master.home="$ROOT" \
  -jar "$ROOT/InkMaster.jar" --config "$ROOT/conf/master.properties" "$@"
