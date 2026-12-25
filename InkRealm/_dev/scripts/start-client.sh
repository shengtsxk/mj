#!/bin/bash
ROOT="/home/user/Doubao/chats/38461511629431042/InkRealm"
cd "$ROOT"
export DISPLAY=:98 LIBGL_ALWAYS_SOFTWARE=1 INKREALM_HOME="$ROOT/_dev/home" INKREALM_USER=testerpass1234te INKREALM_PASS=pass1234
[ -f _dev/game.pid ] && kill "$(cat _dev/game.pid)" 2>/dev/null
sleep 0.4
nohup /home/user/inkrealm_dl/jdk17/bin/java -jar desktop/target/InkRealm.jar "$@" > _dev/logs/game.log 2>&1 &
echo $! > _dev/game.pid
