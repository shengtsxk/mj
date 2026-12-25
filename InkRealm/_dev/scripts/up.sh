#!/bin/bash
# 重启虚拟桌面 :98 与开发版客户端（仅用于自动化实测）
ROOT="/home/user/Doubao/chats/38461511629431042/InkRealm"
cd "$ROOT"
pgrep -f "^/home/user/inkrealm_dl/jdk17/bin/java" | xargs -r kill 2>/dev/null
bash _dev/scripts/start-x.sh >/dev/null 2>&1 || true
rm -f _dev/logs/game.log
DISPLAY=:98 LIBGL_ALWAYS_SOFTWARE=1 INKREALM_HOME="$ROOT/_dev/home" INKREALM_USER=testerpass1234te INKREALM_PASS=pass1234 setsid nohup /home/user/inkrealm_dl/jdk17/bin/java -Xmx512m -jar desktop/target/InkRealm.jar > _dev/logs/game.log 2>&1 < /dev/null &
echo $! > _dev/game.pid
sleep 14
