#!/bin/bash
# 云昭·曦月联机服务器 · 卸载 systemd 服务（保留所有存档）
set -e
if [ "$(id -u)" -ne 0 ]; then echo "[提示] 需要管理员权限： sudo bash deploy/bin/uninstall-systemd.sh"; exit 1; fi
SERVICE="inkrealm-server"
systemctl disable --now "$SERVICE" 2>/dev/null || true
rm -f "/etc/systemd/system/${SERVICE}.service"
systemctl daemon-reload
echo "已卸载 ${SERVICE} 服务；存档目录 server-data/ 未做改动。"
