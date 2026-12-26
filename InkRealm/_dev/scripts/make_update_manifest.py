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
        "寒冷调整为每 3 秒扣 1 点血（酷暑扣血不变）",
        "紧急修复：桌面版启动崩溃（u_cloudQ 着色器 uniform 被驱动优化后报 No uniform），并让缺失 uniform 不再导致闪退；云品质设置现已实际影响高云与云层细节",
        "统一账号互通：手机/新设备登录自动向山河中枢验证已注册账号并本机建档，同一账号全设备通用原密码登录",
        "设置新增「云与细节」页：云品质/云层距离/双层高云/天气半径/可视树叶/平滑光照/群系过渡/实体渲染距离/实体阴影/晕影/区块淡入/Mipmap/高光溢光",
        "物品栏重做为 MC 创造式分类标签 + 9 列灰框格子，手机新增右上角「包」按钮；新增 12 种古建方块与 80+ 新物品（名茶名点/神兵材料等）",
        "火把/篝火升级为真 3D 立体模型 + 火焰粒子；非整格物品改为 3D 立体手持模型；准星选中方块薄黑边并显示所需开采镐级",
        "生物 AI 完善：动物受惊逃跑、狼群集结、怪物走位与残血拉扯、家犬跟随、村民夜间避险归城、动物停驻吃草",
        "安卓：屏幕任意落点点击放置/长按破坏、自动跳跃、Y 轴反转默认开启；主菜单新增常驻「检查更新」按钮",
        "新增新手教程、电脑常驻按键提示、房主作弊开关 /cheats on|off、/gm /give /tp /god 指令与完整 /help 指令集；寒冷掉血大幅放缓",
        "写实渲染升级：金色晚霞体积光、双层体积云、雨后彩虹、雪山大气透视与更薄更精准的选中描边；APK 内置高清素材包，体积达到 150MB+",
        "剑挥舞范围伤害：手持任意剑攻击时自动横扫玩家前方约 160° 扇形内最多 6 个额外目标（68% 伤害并击退）；主目标仍吃全额伤害；新增命中多个目标提示与更长的水墨剑痕",
        "MC 化继续扩张：新增 22 种方块（工作台、书架、琉璃玻璃、干草块、苔藓石砖、白/红/青/黄羊毛、南瓜、西瓜、浮冰、玄曜石、萤石灯、红砖块、深色木板、竹木板、石台阶、青灯、素白墙、冰裂纹窗、雕纹青石）与 30 种物品（木棍、苹果、金苹果、附魔金苹果、面包、熟牛肉、熟猪肉、烤马铃薯、南瓜派、蛋糕、胡萝卜、西瓜片、木炭、燧石、猎弓、箭矢、剪刀、铁粒/金粒、绿宝石与钨金盔甲四件套等）",
        "新增 50+ 合成配方：火把×4、工作台、书架、羊毛染色、干草块↔小麦、玄曜石、浮冰、萤石灯、青灯、面包、金苹果、附魔金苹果、熟肉、烤马铃薯、南瓜派、蛋糕、弓箭、绿宝石/钨金盔甲等；羊现在掉落白羊毛",
        "修复安卓屏幕落点选块偏移：改用真实 3D 透视相机逆投影计算触控射线，手指点哪里就精准选中哪里；顺手优化射线临时对象复用，减少手机 GC 卡顿",
        "立体化重做：火把（世界与手持）升级为石座/木柄/铁箍/火盆/多瓣立体火焰，床/篝火/告示牌/向日葵/玫瑰/兰花盆/感应板/全部作物改成多部件 3D 体素模型，彻底移除十字纸片；剑/镐/斧/铲/锄/盾/全套盔甲/金锭/食物/弓箭/卷轴等手持物品全部重做多层立体模型，不再是一块薄板",
        "素材大扩容：新增 22 张 2048² 写实主题贴图 + 6 张 4K 超清山河画卷（江南水乡/长城云海/桃园/樱湖/雨竹/莲塘/秋枫/雪松/极光/古塔灯火等），APK 内置 37 张高清素材，安装包约 540MB+，电脑端整包与解压目录 1GB+",
        "手机专项性能优化：安卓启用轻量渲染管线（简化天空云层、关闭屏幕空间光追/泛光/帧生成），新增手机档位（流畅/均衡/高/影视级）并自动迁移旧高画质配置，动态分辨率在低帧时降至 50%~70%，视距与实体渲染距离下调，区块生成/网格上传限额收紧并启用轻量立体作物/道具模型，粒子渲染去除每帧临时数组分配；电脑端渲染保持原样",
        "最高区块渲染距离上限提升到 64 区块（电脑端设置滑条 3~64，远景裁剪面随视距自动放大；手机端仍保持 3~6）",
        "月亮贴图换为用户提供的写实满月照（1024² 透明贴图）；新增阴晴圆缺：每月初一新月整夜无月，初二至十四渐盈、十五满月、十六至月底渐亏；每年 7 月 15 日血月，夜空月亮与月晕染血，当夜刷怪频率/妖物概率/上限全部 ×3 并弹出提示",
        "雨雪与季节改为环境效果：全屏季节滤镜移除，季节只作用于天空/地表环境色；头顶整列扫描判断是否露天，在山洞、房屋或屋檐下屏幕雨雪自动淡出、可以躲雪避雨，室内降雨降温也同步减小",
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

def _read_build():
    try:
        with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "core", "src", "main", "resources", "version.properties"), "r", encoding="utf-8") as f:
            for ln in f:
                if ln.strip().startswith("build="):
                    return int(ln.strip().split("=", 1)[1])
    except Exception:
        pass
    return 194

manifest = {
    "version": version,
    "build": _read_build(),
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