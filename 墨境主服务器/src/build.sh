#!/bin/bash
# 重新编译云昭·曦月主服务器 InkMaster.jar（需要 JDK 17+；默认优先用 ../runtime 之外的系统 JDK）
# 用法：bash src/build.sh
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
JAVAC=""; JAR=""
if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/javac" ]; then JAVAC="$JAVA_HOME/bin/javac"; JAR="$JAVA_HOME/bin/jar"
elif [ -x "/home/user/inkrealm_dl/jdk17/bin/javac" ]; then JAVAC="/home/user/inkrealm_dl/jdk17/bin/javac"; JAR="/home/user/inkrealm_dl/jdk17/bin/jar"
elif command -v javac >/dev/null 2>&1; then JAVAC="$(command -v javac)"; JAR="$(command -v jar)"
else echo "[错误] 未找到 JDK 17+（javac）。可设置 JAVA_HOME 后重试，或直接使用现成的 InkMaster.jar。"; exit 1; fi
BUILD="$ROOT/build"
rm -rf "$BUILD"; mkdir -p "$BUILD/classes"
"$JAVAC" -encoding UTF-8 -cp "lib/gdx-1.14.2.jar:lib/gdx-jnigen-loader-2.5.2.jar" -d "$BUILD/classes" src/inkrealm/master/MasterServer.java
printf 'Manifest-Version: 1.0\r\nMain-Class: inkrealm.master.MasterServer\r\nClass-Path: lib/gdx-1.14.2.jar lib/gdx-jnigen-loader-2.5.2.jar\r\n' > "$BUILD/MANIFEST.MF"
"$JAR" cfm "$ROOT/InkMaster.jar" "$BUILD/MANIFEST.MF" -C "$BUILD/classes" .
rm -rf "$BUILD"
echo "[云昭·曦月] 编译完成：$ROOT/InkMaster.jar（重启主服务器后生效）"