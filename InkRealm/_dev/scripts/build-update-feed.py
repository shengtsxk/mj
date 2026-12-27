#!/usr/bin/env python3
"""Builds an incremental hot-update feed (update.json + files/) for the InkRealm launcher.
Usage: build-update-feed.py <extras-dir> <feed-out-dir> [version]
"""
import hashlib, json, os, shutil, sys, time

extras = sys.argv[1] if len(sys.argv) > 1 else "_dev/release/extras"
feed = sys.argv[2] if len(sys.argv) > 2 else "_dev/release/update-feed"
version = sys.argv[3] if len(sys.argv) > 3 else "1.3.1"

if os.path.isdir(feed):
    shutil.rmtree(feed)
os.makedirs(os.path.join(feed, "files/content"), exist_ok=True)
os.makedirs(os.path.join(feed, "files/mods"), exist_ok=True)

entries = []

def add(src, dest, hot=True):
    target = os.path.join(feed, "files", dest)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    shutil.copyfile(src, target)
    with open(target, "rb") as f:
        data = f.read()
    entries.append({
        "path": dest,
        "url": "files/" + dest,
        "sha256": hashlib.sha256(data).hexdigest(),
        "size": len(data),
        "hot": hot,
    })

TAG = version
add(os.path.join(extras, "tips-%s.txt" % TAG), "content/tips.txt", True)
add(os.path.join(extras, "motd-%s.txt" % TAG), "content/motd.txt", True)
add(os.path.join(extras, "patchnotes-%s.txt" % TAG), "content/patchnotes-%s.txt" % TAG, True)
add(os.path.join(extras, "news-%s.json" % TAG), "content/news.json", True)
add(os.path.join(extras, "mods/听泉书斋.jar"), "mods/听泉书斋.jar", True)
add(os.path.join(extras, "mods/观星台.jar"), "mods/观星台.jar", True)
add(os.path.join(extras, "mods/松风雅集.jar"), "mods/松风雅集.jar", True)
add(os.path.join(extras, "InkServer-%s.jar" % TAG), "InkServer.jar", False)

manifest = {
    "version": version,
    "title": "百炼成器 · 山野生灵",
    "releasedAt": time.strftime("%Y-%m-%d"),
    "notes": [
        "1.3.1 配套云昭·曦月 1.3.0：每日一帖与卷首语焕新为「百炼成器 · 山野生灵」",
        "「观星台」v1.1.0 与「松风雅集」v1.4.0 同步送达，模组内容即时生效",
        "联机服务端 InkServer 1.3.1：下次启动生效",
    ],
    "files": entries,
}
with open(os.path.join(feed, "update.json"), "w", encoding="utf-8") as f:
    json.dump(manifest, f, ensure_ascii=False, indent=2)
print("FEED_READY", feed, "version", version, "files", len(entries), "bytes", sum(e["size"] for e in entries))