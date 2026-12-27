#!/bin/bash
# 云昭·曦月主服务器 · 后台启动（日志写入 logs/console.log）
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
PIDFILE="$ROOT/logs/master.pid"
if [ -f "$PIDFILE" ] && kill -0 "$(cat "$PIDFILE")" 2>/dev/null; then
  echo "[云昭·曦月] 主服务器已在运行（PID $(cat "$PIDFILE")）"; exit 0
fi
JAVA=""
if [ -x "$ROOT/runtime/bin/java" ]; then JAVA="$ROOT/runtime/bin/java"
elif [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then JAVA="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1; then JAVA="$(command -v java)"
fi
if [ -z "$JAVA" ]; then echo "[错误] 未找到 Java 17+"; exit 1; fi
mkdir -p "$ROOT/logs"
setsid nohup "$JAVA" -Xmx256m -Dfile.encoding=UTF-8 -Dinkrealm.master.home="$ROOT" \
  -jar "$ROOT/InkMaster.jar" --config "$ROOT/conf/master.properties" >> "$ROOT/logs/console.log" 2>&1 < /dev/null &
echo $! > "$PIDFILE"
sleep 2
if kill -0 "$(cat "$PIDFILE")" 2>/dev/null; then
  echo "[云昭·曦月] 主服务器已后台启动（PID $(cat "$PIDFILE")）"
  echo "        管理后台: http://127.0.0.1:8790/admin"
  echo "        状态接口: http://127.0.0.1:8790/api/status"
  echo "        查看日志: tail -f logs/console.log"
else
  echo "[错误] 启动失败，请查看 logs/console.log"; exit 1
fi
