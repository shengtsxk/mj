#!/bin/bash
ROOT="/home/user/Doubao/chats/38461511629431042/InkRealm"
D=":98"
if ! xdpyinfo -display "$D" >/dev/null 2>&1; then
  rm -f /tmp/.X98-lock /tmp/.X11-unix/X98 2>/dev/null || true
  setsid nohup Xvfb "$D" -screen 0 1600x1000x24 -ac +extension GLX +render -noreset > "$ROOT/_dev/logs/xvfb.log" 2>&1 < /dev/null &
  echo $! > "$ROOT/_dev/xvfb.pid"
  for i in 1 2 3 4 5 6; do sleep 0.5; xdpyinfo -display "$D" >/dev/null 2>&1 && break; done
fi
xdpyinfo -display "$D" >/dev/null 2>&1