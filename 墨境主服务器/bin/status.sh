#!/bin/bash
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PIDFILE="$ROOT/logs/master.pid"
if [ -f "$PIDFILE" ] && kill -0 "$(cat "$PIDFILE")" 2>/dev/null; then echo "主服务器: 运行中 (PID $(cat "$PIDFILE"))"; else echo "主服务器: 未运行"; fi
if command -v curl >/dev/null 2>&1; then
  echo -n "健康检查: "; curl -s --noproxy '*' --max-time 2 "http://127.0.0.1:8790/api/ping" || echo "（无响应）"; echo
  echo -n "运行概览: "; curl -s --noproxy '*' --max-time 2 "http://127.0.0.1:8790/api/status" || echo "（无响应）"; echo
fi
