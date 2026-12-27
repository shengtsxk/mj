#!/bin/bash
# 云昭·曦月服务器存档备份： tar.gz 打包 server-data 到 backups/
# 用法： bash deploy/bin/backup.sh        可加入 crontab： 0 4 * * * /path/deploy/bin/backup.sh
set -e
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
DATA="$ROOT/server-data"
OUT="$ROOT/backups"
mkdir -p "$OUT"
if [ ! -d "$DATA" ]; then echo "未找到存档目录: $DATA"; exit 1; fi
STAMP="$(date +%Y%m%d-%H%M%S)"
FILE="$OUT/inkrealm-server-data-$STAMP.tar.gz"
tar -czf "$FILE" -C "$ROOT" server-data
# 仅保留最近 20 份备份
ls -1t "$OUT"/inkrealm-server-data-*.tar.gz 2>/dev/null | tail -n +21 | xargs -r rm -f
echo "备份完成: $FILE ($(du -h "$FILE" | cut -f1))"
