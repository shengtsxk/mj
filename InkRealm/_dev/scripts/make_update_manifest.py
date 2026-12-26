#!/usr/bin/env python3
"""Generates the GitHub-hosted incremental hot-update feed for the InkRealm launcher.

Usage: make_update_manifest.py <release-dir> <feed-out-dir> [version]

<release-dir> is _dev/release/InkRealm (or an extracted desktop release). The script copies the
managed files into <feed-out-dir>/files/ and writes <feed-out-dir>/update.json with fresh SHA-256
checksums, so the next time the launcher checks for updates it only downloads files that changed.
"""
import hashlib
import io
import json
import os
import shutil
import sys
import time

if len(sys.argv) < 3:
    print(__doc__)
    sys.exit(2)

rel = os.path.abspath(sys.argv[1])
out = os.path.abspath(sys.argv[2])
version = sys.argv[3] if len(sys.argv) > 3 else "1.9.1"

# Keep this list in sync with "managed" in _dev/scripts/build-release.sh (config/installed.json).
def managed_files(version):
    return [
        ("InkRealm.jar", False),
        ("InkLauncher.jar", False),
        ("InkServer.jar", False),
        ("lib/inkrealm-core-%s.jar" % version, False),
        ("mods/松风雅集.jar", True),
        ("mods/竹月园林.jar", True),
        ("content/tips.txt", True),
        ("content/motd.txt", True),
        ("content/news.json", True),
    ]

TITLES = {"1.9.0": "1.9.0 灵境大改 · 十一群系", "1.9.1": "1.9.1 山河中枢 · 自动更新 / 账号管理 / 好友面板"}
NOTES = {
    "1.9.0": [
        "世界高度上限提升到 128 格、地底约 300 格基岩封底；七种世界类型与十一种气候群系按概率交错随机生成",
        "新增桃树、柳树、樱花树；远景去雾，光追强度上限放大到 200%，月亮换成真实满月贴图",
        "工具等级掉落：方块需要达到对应镐级才会掉落；手机改为点击放置、长按破坏与平滑转视角",
        "夜晚与地底新增墨傀、白骨妖、山魈、赤魇；新增床、煤炭、木斧配方；联机大厅支持自动连服",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.9.1": [
        "统一账号互通：手机/新设备游戏登录界面自动向山河中枢验证已注册账号并本机建档；同一账号在所有设备与世界房间使用原密码登录，房间服务端向中枢统一验证",
        "每次启动自动检查更新：桌面启动器发现新版本自动增量热更新，启动器自身安全重启替换；手机/桌面游戏主菜单发现新版本自动弹窗并打开下载页",
        "新增账号管理：启动器与游戏内均可查看本机账号、修改密码、注销账号、退出/切换账号、自动登录状态",
        "新增好友面板：桌面启动器连接山河中枢同步账号，查看好友在线/离线与所在位置、在线旅人、按名字添加/删除好友，12 秒自动刷新",
        "游戏内社交面板升级为「好友面板」：好友请求、房间旅人、私信、公告一应俱全；手机右上角「友」或电脑 O 键打开",
        "山河中枢实时统计（在线人数/去重注册数，3 秒刷新）与全链路防大小写、全半角重名继续生效；好友在线状态由中枢心跳刷新",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ]
}

if os.path.isdir(out):
    shutil.rmtree(out)
os.makedirs(os.path.join(out, "files"), exist_ok=True)

entries = []
for relpath, hot in managed_files(version):
    src = os.path.join(rel, relpath)
    if not os.path.isfile(src):
        raise SystemExit("missing release file: %s" % src)
    dst = os.path.join(out, "files", relpath)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    shutil.copyfile(src, dst)
    with open(dst, "rb") as f:
        data = f.read()
    entries.append({
        "path": relpath,
        "url": "files/" + relpath,
        "sha256": hashlib.sha256(data).hexdigest(),
        "size": len(data),
        "hot": hot,
    })

manifest = {
    "version": version,
    "build": 193,
    "title": TITLES.get(version, "墨境 " + version),
    "releasedAt": time.strftime("%Y-%m-%d"),
    "notes": NOTES.get(version, ["墨境 %s 更新" % version]),
    "downloadUrl": "https://github.com/shengtsxk/mj/releases/latest/download/InkRealm-Desktop.zip",
    "apkUrl": "https://github.com/shengtsxk/mj/releases/latest/download/InkRealm.apk",
    "files": entries,
}
with io.open(os.path.join(out, "update.json"), "w", encoding="utf-8") as f:
    json.dump(manifest, f, ensure_ascii=False, indent=2)
    f.write("\n")
print("UPDATE_FEED_READY", out, "version", version, "files", len(entries), "bytes", sum(e["size"] for e in entries))