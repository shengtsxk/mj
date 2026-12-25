#!/bin/bash
# 一键发布《墨境 InkRealm》新版本到 GitHub：
#   构建 → 刷新 update/ 增量清单 → 更新主服务器 feed.json → 打包 → commit/push → 上传 GitHub Release 资产
#
# 用法（在仓库根目录执行）：
#   GITHUB_TOKEN=<有 repo 权限的 Token> bash scripts/publish-release.sh [版本号]
# 可选环境变量：
#   SKIP_BUILD=1   跳过构建（直接用现有发行树重新生成清单与打包）
#   SKIP_PUSH=1    只构建/打包，不提交不推送
#   SKIP_UPLOAD=1  不创建 Release、不上传资产
#   INKREALM_CACHE 运行时缓存目录（含 linux-runtime / windows-runtime，默认复用主工程 _dev/release）
set -euo pipefail

REPO="$(cd "$(dirname "$0")/.." && pwd)"
cd "$REPO"
OWNER_REPO="shengtsxk/mj"
PRIMARY_ROOT="${INKREALM_PRIMARY_ROOT:-/home/user/Doubao/chats/38461511629431042}"
VERSION="${1:-$(grep -E '^version=' InkRealm/core/src/main/resources/version.properties | cut -d= -f2 | tr -d '\r ')}"
[ -n "$VERSION" ] || { echo "无法确定版本号"; exit 1; }
echo "== 墨境发布 v$VERSION -> https://github.com/$OWNER_REPO =="

if [ "${SKIP_UPLOAD:-0}" != "1" ] && [ -z "${GITHUB_TOKEN:-}" ]; then
  echo "需要设置 GITHUB_TOKEN（GitHub → Settings → Developer settings → Personal access tokens，含 repo 权限）"; exit 1
fi

if [ -z "${INKREALM_CACHE:-}" ]; then
  if [ ! -d "$REPO/InkRealm/_dev/release/windows-runtime" ] && [ -d "$PRIMARY_ROOT/InkRealm/_dev/release/windows-runtime" ]; then
    INKREALM_CACHE="$PRIMARY_ROOT/InkRealm/_dev/release"
  else
    INKREALM_CACHE="$REPO/InkRealm/_dev/release"
  fi
fi
export INKREALM_CACHE
echo "运行时缓存: $INKREALM_CACHE"

if [ "${SKIP_BUILD:-0}" != "1" ]; then
  echo "[1/5] 编译 Java 模块"
  bash InkRealm/_dev/scripts/build-dev.sh
  echo "[2/5] 组装桌面发行树"
  bash InkRealm/_dev/scripts/build-release.sh
  echo "[3/5] 构建安卓 APK"
  bash InkRealm/_dev/scripts/build-apk.sh
  echo "[4/5] 编译主服务器"
  bash 墨境主服务器/src/build.sh
fi

REL="InkRealm/_dev/release/InkRealm"
mkdir -p dist
# APK 同步进桌面发行树（桌面包内的 android/InkRealm.apk 与安卓包保持一致）
if [ -f InkRealm/android/InkRealm.apk ]; then
  cp -f InkRealm/android/InkRealm.apk "$REL/android/InkRealm.apk"
  cp -f InkRealm/android/InkRealm.apk dist/InkRealm.apk
fi
[ -f dist/InkRealm.apk ] || { echo "缺少 dist/InkRealm.apk（请先构建 APK）"; exit 1; }

# 主服务器打包所需：core jar、服务端 jar 与双系统运行时
mkdir -p 墨境主服务器/lib 墨境主服务器/data
cp -f "$REL/lib/inkrealm-core-$VERSION.jar" "墨境主服务器/lib/inkrealm-core-$VERSION.jar"
cp -f "$REL/InkServer.jar" "墨境主服务器/InkServer.jar"
# 主服务器主程序（此前漏打包，导致解压后无法直接启动）
if [ -f "$PRIMARY_ROOT/墨境主服务器/InkMaster.jar" ]; then
  cp -f "$PRIMARY_ROOT/墨境主服务器/InkMaster.jar" "墨境主服务器/InkMaster.jar"
fi
[ -f "墨境主服务器/InkMaster.jar" ] || { echo "缺少 墨境主服务器/InkMaster.jar"; exit 1; }
[ -f "墨境主服务器/InkServer.jar" ] || { echo "缺少 墨境主服务器/InkServer.jar"; exit 1; }
for rt in runtime runtime-win; do
  if [ ! -d "墨境主服务器/$rt" ] && [ -d "$PRIMARY_ROOT/墨境主服务器/$rt" ]; then
    cp -a "$PRIMARY_ROOT/墨境主服务器/$rt" "墨境主服务器/$rt"
  fi
done

echo "[5/5] 刷新更新清单 update/"
python3 InkRealm/_dev/scripts/make_update_manifest.py "$REL" update "$VERSION"
rm -rf InkRealm/_dev/release/update-feed && cp -a update InkRealm/_dev/release/update-feed
rm -rf "$REL/update-feed" && cp -a update "$REL/update-feed"

python3 - <<'PYEOF'
import hashlib, json, os
rel = 'InkRealm/_dev/release/InkRealm'
inst = json.load(open(rel + '/config/installed.json', encoding='utf-8'))['files']
m = json.load(open('update/update.json', encoding='utf-8'))
for f in m['files']:
    h = hashlib.sha256(open(os.path.join(rel, f['path']), 'rb').read()).hexdigest()
    assert h == f['sha256'], 'update/update.json 哈希不一致: ' + f['path']
    assert inst.get(f['path']) == h, 'config/installed.json 与清单不一致: ' + f['path']
print('更新清单校验通过:', m['version'], len(m['files']), '个文件')
PYEOF

python3 - "$VERSION" <<'PYEOF'
import hashlib, io, json, sys, time
version = sys.argv[1]
m = json.load(io.open('update/update.json', encoding='utf-8'))
data = open('dist/InkRealm.apk', 'rb').read()
fp = '墨境主服务器/data/feed.json'
try:
    d = json.load(io.open(fp, encoding='utf-8'))
except Exception:
    d = {}
old_ver = d.get('version', '')
history = d.get('history', [])
if old_ver and old_ver != version:
    history.insert(0, {'version': old_ver, 'notes': d.get('notes', '')})
notes = d.get('notes', '') if (old_ver == version and d.get('notes')) else ('v%s %s：%s' % (version, m.get('title', ''), '；'.join(m.get('notes', []))))
d.update({
    'version': version,
    'notes': notes,
    'downloadUrl': 'https://github.com/shengtsxk/mj/releases/latest/download/InkRealm-Desktop.zip',
    'apkUrl': 'https://github.com/shengtsxk/mj/releases/latest/download/InkRealm.apk',
    'sha256': hashlib.sha256(data).hexdigest(),
    'size': len(data),
    'publishedAt': int(time.time() * 1000),
    'history': history[:20],
})
json.dump(d, io.open(fp, 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
print('主服务器 data/feed.json 已更新为 v' + version)
PYEOF

echo "[打包] dist/InkRealm-Desktop.zip / InkRealm-Server.zip"
(cd InkRealm/_dev/release && rm -f "$REPO/dist/InkRealm-Desktop.zip" && zip -r -q "$REPO/dist/InkRealm-Desktop.zip" InkRealm)
rm -f dist/InkRealm-Server.zip
zip -r -q dist/InkRealm-Server.zip 墨境主服务器
python3 - <<'PYEOF' > dist/RELEASE_NOTES.md
import json
m = json.load(open('update/update.json', encoding='utf-8'))
print('## 墨境 InkRealm v%s · %s\n' % (m['version'], m['title']))
for n in m.get('notes', []):
    print('- ' + n)
print('\n### 下载\n')
print('- 安卓 APK：[InkRealm.apk](https://github.com/shengtsxk/mj/releases/latest/download/InkRealm.apk)')
print('- 电脑桌面端：[InkRealm-Desktop.zip](https://github.com/shengtsxk/mj/releases/latest/download/InkRealm-Desktop.zip)')
print('- 主服务器：[InkRealm-Server.zip](https://github.com/shengtsxk/mj/releases/latest/download/InkRealm-Server.zip)')
print('\n启动器「检查更新」清单：https://raw.githubusercontent.com/shengtsxk/mj/main/update/update.json')
PYEOF
ls -lh dist/

if [ "${SKIP_PUSH:-0}" != "1" ]; then
  git config user.name >/dev/null 2>&1 || git config user.name "shengtsxk"
  git config user.email >/dev/null 2>&1 || git config user.email "shengtsxk@users.noreply.github.com"
  git add -A
  if git diff --cached --quiet; then
    echo "源码无变化，跳过提交"
  else
    git commit -q -m "release: 墨境 v$VERSION"
    echo "已提交 $(git rev-parse --short HEAD)"
  fi
  if [ -n "${GITHUB_TOKEN:-}" ]; then
    git push -q "https://x-access-token:${GITHUB_TOKEN}@github.com/${OWNER_REPO}.git" HEAD
  else
    git push -q origin HEAD
  fi
  echo "已推送到 origin main"
fi

if [ "${SKIP_UPLOAD:-0}" != "1" ]; then
  python3 scripts/publish_github_release.py "$OWNER_REPO" "v$VERSION" "墨境 InkRealm v$VERSION" dist/RELEASE_NOTES.md dist/InkRealm.apk dist/InkRealm-Desktop.zip dist/InkRealm-Server.zip
fi
echo "发布完成：https://github.com/$OWNER_REPO/releases/tag/v$VERSION"