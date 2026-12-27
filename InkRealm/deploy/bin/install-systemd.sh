#!/bin/bash
# 云昭·曦月联机服务器 · Linux 一键安装为 systemd 开机自启服务
# 用法： sudo bash deploy/bin/install-systemd.sh
set -e
if [ "$(id -u)" -ne 0 ]; then
  echo "[提示] 需要管理员权限： sudo bash deploy/bin/install-systemd.sh"
  exit 1
fi
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SERVICE="inkrealm-server"
UNIT="/etc/systemd/system/${SERVICE}.service"
SERVICE_USER="${INKREALM_SERVICE_USER:-${SUDO_USER:-root}}"
if ! id "$SERVICE_USER" >/dev/null 2>&1; then SERVICE_USER="root"; fi

JAVA=""
if [ -x "$ROOT/runtime/bin/java" ]; then JAVA="$ROOT/runtime/bin/java"
elif [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then JAVA="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1; then JAVA="$(command -v java)"
else
  echo "[错误] 未找到 Java 17+。请先安装（Ubuntu/Debian: apt install -y openjdk-17-jre-headless；CentOS/Rocky: dnf install -y java-17-openjdk-headless）"
  exit 1
fi

chmod +x "$ROOT/deploy/bin/"*.sh
mkdir -p "$ROOT/server-data" "$ROOT/backups" "$ROOT/logs"
if [ "$SERVICE_USER" != "root" ]; then
  chown -R "$SERVICE_USER":"$SERVICE_USER" "$ROOT/server-data" "$ROOT/backups" "$ROOT/logs" 2>/dev/null || true
fi

cat > "$UNIT" <<UNIT_EOF
[Unit]
Description=InkRealm Multiplayer Server (云昭·曦月联机服务器)
After=network-online.target
Wants=network-online.target

[Service]
Type=simple
User=${SERVICE_USER}
WorkingDirectory=${ROOT}
ExecStart="${JAVA}" -Xms256m -Xmx1G -Dfile.encoding=UTF-8 -jar "${ROOT}/InkServer.jar" --config "${ROOT}/deploy/conf/server.properties"
Restart=always
RestartSec=3
SuccessExitStatus=143
TimeoutStopSec=20
LimitNOFILE=65536
StandardOutput=journal
StandardError=journal

[Install]
WantedBy=multi-user.target
UNIT_EOF

systemctl daemon-reload
systemctl enable "$SERVICE" >/dev/null
systemctl restart "$SERVICE"
sleep 1
echo "=============================================================="
echo " 云昭·曦月联机服务器已安装并启动（系统服务名：${SERVICE}）"
echo "  运行用户 : ${SERVICE_USER}"
echo "  根目录   : ${ROOT}"
echo "  游戏端口 : TCP 25570  （云服务器请在安全组放行）"
echo "  状态页面 : http://服务器IP:8788/       健康检查 /health"
echo "--------------------------------------------------------------"
echo "  查看状态 : systemctl status ${SERVICE}"
echo "  实时日志 : journalctl -u ${SERVICE} -f"
echo "  重启服务 : systemctl restart ${SERVICE}"
echo "  停止服务 : systemctl stop ${SERVICE}"
echo "  卸载服务 : sudo bash ${ROOT}/deploy/bin/uninstall-systemd.sh"
echo "=============================================================="
systemctl --no-pager --lines=6 status "$SERVICE" || true
