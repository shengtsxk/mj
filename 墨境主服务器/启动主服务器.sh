#!/bin/bash
# 双击（或在终端执行）启动墨境主服务器；关闭此终端窗口即停止服务
DIR="$(cd "$(dirname "$0")" && pwd)"
bash "$DIR/bin/start.sh"
