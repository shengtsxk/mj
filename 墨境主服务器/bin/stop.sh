#!/bin/bash
# 云昭·曦月主服务器 · 停止（先优雅通知主服务器停掉所有世界房间，再兜底清理残留子进程）
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PIDFILE="$ROOT/logs/master.pid"
if [ -f "$PIDFILE" ]; then
  PID="$(cat "$PIDFILE")"
  if kill -0 "$PID" 2>/dev/null; then
    kill "$PID" 2>/dev/null
    for i in $(seq 1 30); do kill -0 "$PID" 2>/dev/null || break; sleep 0.3; done
    kill -9 "$PID" 2>/dev/null || true
  fi
  rm -f "$PIDFILE"
fi
# 兜底：主服务器异常退出时，清理本目录启动过的世界房间进程
for p in $(pgrep -f "$ROOT/InkServer.jar" 2>/dev/null); do
  [ "$p" = "$$" ] && continue
  kill "$p" 2>/dev/null || true
done
echo "[云昭·曦月] 主服务器与所有世界房间已停止"
