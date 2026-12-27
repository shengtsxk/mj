#!/usr/bin/env python3
"""Builds the extra mods used by the 1.0.1 hot-update demo feed (new mod 听泉书斋 + 松风雅集 1.3.0)."""
import hashlib, json, os, sys, zipfile

OUT = sys.argv[1] if len(sys.argv) > 1 else "_dev/release/extras"
os.makedirs(os.path.join(OUT, "mods"), exist_ok=True)

def write_mod(fname, mod_id, meta, blocks, populate, icon):
    manifest = {
        "id": mod_id, "name": meta["name"], "version": meta["version"], "author": meta["author"],
        "description": meta["description"], "icon": "assets/icon.svg", "blocks": blocks, "populate": populate,
    }
    path = os.path.join(OUT, "mods", fname)
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("mod.json", json.dumps(manifest, ensure_ascii=False, indent=2))
        z.writestr("assets/icon.svg", icon)
        z.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nMod-Id: %s\r\nMod-Version: %s\r\n" % (mod_id, meta["version"]))
    print("built", path, os.path.getsize(path))

# New mod delivered through the 1.0.1 hot-update feed
write_mod("听泉书斋.jar", "tingquan", {
    "name": "听泉书斋", "version": "1.0.0", "author": "云昭·曦月模组工坊",
    "description": "听泉灯、书卷砖与墨玉案：在山涧旁搭一间临水书斋，夜里听泉读书。",
}, [
    {"key": "spring_lantern", "name": "听泉灯", "tile": 28, "luminance": 0.92, "hardness": 0.5},
    {"key": "scroll_brick", "name": "书卷砖", "tile": 27, "hardness": 0.85},
    {"key": "ink_slab", "name": "墨玉案", "tile": 30, "hardness": 0.8},
], [
    {"block": "spring_lantern", "on": ["grass", "moss_stone"], "count": 1, "chance": 0.18, "minY": 32, "maxY": 60,
     "worldTypes": ["shanshui", "bamboo"]}
], "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'><rect width='64' height='64' rx='12' fill='#e9e2d2'/><path d='M14 46 Q32 34 50 46' stroke='#5b7d70' stroke-width='4' fill='none'/><rect x='27' y='18' width='10' height='16' rx='4' fill='#d9a441'/><path d='M32 12 v6 M32 34 v6' stroke='#3a2b20' stroke-width='3'/></svg>")

# Updated 松风雅集 1.3.0 (rebalanced lantern density, refreshed description)
write_mod("松风雅集.jar", "songfeng", {
    "name": "松风雅集", "version": "1.3.0", "author": "绝世年华工作室",
    "description": "松间灯火、云纹木板、青玉砖与墨痕石：为山水添四件雅物。1.3.0 调整松风灯在山脊的分布，灯火更疏朗。",
}, [
    {"key": "pine_lantern", "name": "松风灯", "tile": 28, "luminance": 0.95, "hardness": 0.5},
    {"key": "cloud_planks", "name": "云纹木板", "tile": 29, "hardness": 0.7},
    {"key": "jade_brick", "name": "青玉砖", "tile": 27, "hardness": 0.9},
    {"key": "ink_stone", "name": "墨痕石", "tile": 30, "hardness": 0.8},
], [
    {"block": "pine_lantern", "on": ["grass", "moss_stone", "snow"], "count": 1, "chance": 0.22, "minY": 30, "maxY": 66,
     "worldTypes": ["shanshui", "snow", "islands"]}
], "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'><rect width='64' height='64' rx='12' fill='#efe6d4'/><path d='M32 8 L44 28 H20 Z' fill='#2f4a3e'/><rect x='25' y='28' width='14' height='24' rx='3' fill='#d9a441'/><path d='M32 52 v8' stroke='#3a2b20' stroke-width='4'/></svg>")

# Updated content files for 1.0.1
with open(os.path.join(OUT, "tips-1.0.1.txt"), "w", encoding="utf-8") as f:
    f.write("""按住 V 键可向同屋旅人语音传音；按 O 打开社交面板添加好友。
山水卷宗会自动落款保存，退出前也可在暂停菜单手动保存。
右键放置方块、左键破坏；按 E 打开方块图鉴挑选心仪的建材。
创造模式下双击空格即可御风飞行，按 F 也能随时切换。
联机时「松风雅集」「竹月园林」的灯火只在部分区块出现，留心山谷深处。
热更新只下载变化的文件，校验 SHA-256 后原子替换，失败会自动回滚。
水边适合建亭，山顶适合立塔；不同地貌有自己的古松、墨梅与修竹。
按 F3 可查看坐标、种子、帧率与光追状态，方便与好友分享位置。
1.0.1 新增模组「听泉书斋」：临水而居，夜里听泉读书，灯火自山涧亮起。
按 O 打开社交面板，可查看好友请求、房间旅人与私信收件箱。
""")
with open(os.path.join(OUT, "motd-1.0.1.txt"), "w", encoding="utf-8") as f:
    f.write("云昭·曦月 1.0.1 · 听泉书斋入驻：新模组、松风雅集 1.3.0 与山居手记已通过热更新送达。\n")
with open(os.path.join(OUT, "patchnotes-1.0.1.txt"), "w", encoding="utf-8") as f:
    f.write("""云昭·曦月 · 山居手记 1.0.1
======================
【新增模组】听泉书斋 v1.0.0 —— 听泉灯、书卷砖、墨玉案
【模组更新】松风雅集 v1.3.0 —— 松风灯分布更疏朗，雪原与草甸皆有松间灯火
【内容更新】卷首语、山居手记与每日一帖（motd）焕新
【服务端更新】InkServer 1.0.1（下次启动生效）
【热更新机制】增量清单 + SHA-256 校验 + 旧文件自动备份 + 失败整体回滚
""")
with open(os.path.join(OUT, "news-1.0.1.json"), "w", encoding="utf-8") as f:
    f.write('{"title":"听泉书斋，山居新客","text":"听泉灯在涧边亮起，松风雅集 1.3.0 疏朗了山脊灯火；新模组与山居手记已随热更新送入你的云昭·曦月。"}')
# ================= 1.1.1 hot-update content (听泉书斋 + 松风雅集 1.3.0 + refreshed copy + InkServer 1.1.1)
with open(os.path.join(OUT, "tips-1.1.1.txt"), "w", encoding="utf-8") as f:
    f.write("""登录时勾选「下次自动登录」，之后启动游戏会自动免密续玩；在设置里可随时开关。
1.1.1 新模组「听泉书斋」已随热更新入驻：听泉灯、书卷砖与墨玉案，临水书斋夜里听泉。
山谷间的四角亭、石灯、玉碑与花洲会与灯火互相映照，夜幕降临时不妨在亭下驻足。
按住 V 键可向同屋旅人语音传音；按 O 打开社交面板添加好友与发送私信。
右键放置方块、左键破坏；按 E 打开方块图鉴挑选心仪的建材。
创造模式下双击空格即可御风飞行，按 F 也能随时切换。
按 F3 可查看坐标、种子、帧率与光追状态；设置里可调全屏、帧率上限与界面字号。
联机服务器支持 systemd 与 Docker 部署，浏览器访问 8788 端口即可查看运行状态。
热更新只下载变化的文件，校验 SHA-256 后原子替换，失败会自动回滚。
""")
with open(os.path.join(OUT, "motd-1.1.1.txt"), "w", encoding="utf-8") as f:
    f.write("云昭·曦月 1.1.1 · 听泉书斋入驻：新模组、松风雅集 1.3.0、服务端 1.1.1 与灯火手记已通过热更新送达。\n")
with open(os.path.join(OUT, "patchnotes-1.1.1.txt"), "w", encoding="utf-8") as f:
    f.write("""云昭·曦月 · 灯火手记 1.1.1
========================
【新增模组】听泉书斋 v1.0.0 —— 听泉灯、书卷砖、墨玉案，临水而居，夜里听泉读书
【模组更新】松风雅集 v1.3.0 —— 松风灯分布更疏朗，雪原与草甸皆有松间灯火
【光影增强】灯笼点光源、水面波光倒影、青绿氛围溢光与夜间月色提亮
【世界焕新】四角亭、石灯双柱、墨玉碑刻与落英花洲四类地标
【服务端更新】InkServer 1.1.1（下次启动生效；HTTP 状态页与部署套件见 deploy/）
【热更新机制】增量清单 + SHA-256 校验 + 旧文件自动备份 + 失败整体回滚
""")
with open(os.path.join(OUT, "news-1.1.1.json"), "w", encoding="utf-8") as f:
    f.write('{"title":"听泉书斋，灯火新章","text":"听泉灯在涧边亮起，松风雅集 1.3.0 疏朗了山脊灯火；新模组、服务端 1.1.1 与灯火手记已随热更新送入你的云昭·曦月。"}')

# ================= 1.2.1 hot-update content (观星台 + 松风雅集 1.4.0 + fresh copy)
write_mod("观星台.jar", "starwatch", {
    "name": "观星台", "version": "1.1.0", "author": "云昭·曦月模组工坊",
    "description": "观星灯、天河砖与司南基座：择一处高台仰望星月，记录四时更迭与月相盈亏。",
}, [
    {"key": "star_lantern", "name": "观星灯", "tile": 28, "luminance": 0.95, "hardness": 0.5},
    {"key": "milky_brick", "name": "天河砖", "tile": 29, "hardness": 0.8},
    {"key": "sundial_base", "name": "司南基座", "tile": 30, "hardness": 0.9},
], [
    {"block": "star_lantern", "on": ["grass", "moss_stone", "snow"], "count": 1, "chance": 0.16, "minY": 36, "maxY": 72,
     "worldTypes": ["shanshui", "islands", "snow"]}
], "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'><rect width='64' height='64' rx='12' fill='#1f2a3a'/><circle cx='32' cy='26' r='11' fill='#f1e6c8'/><path d='M32 40 v12 M24 52 h16' stroke='#d9a441' stroke-width='4'/><circle cx='46' cy='14' r='2' fill='#f1e6c8'/><circle cx='16' cy='20' r='1.6' fill='#f1e6c8'/></svg>")
write_mod("松风雅集.jar", "songfeng", {
    "name": "松风雅集", "version": "1.4.0", "author": "绝世年华工作室",
    "description": "松间灯火、云纹木板、青玉砖与墨痕石：为山水添四件雅物。1.4.0 松风灯亦点缀秋季山脊与雪坡。",
}, [
    {"key": "pine_lantern", "name": "松风灯", "tile": 28, "luminance": 0.95, "hardness": 0.5},
    {"key": "cloud_planks", "name": "云纹木板", "tile": 29, "hardness": 0.7},
    {"key": "jade_brick", "name": "青玉砖", "tile": 27, "hardness": 0.9},
    {"key": "ink_stone", "name": "墨痕石", "tile": 30, "hardness": 0.8},
], [
    {"block": "pine_lantern", "on": ["grass", "moss_stone", "snow"], "count": 1, "chance": 0.24, "minY": 30, "maxY": 70,
     "worldTypes": ["shanshui", "snow", "islands"]}
], "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'><rect width='64' height='64' rx='12' fill='#efe6d4'/><path d='M32 8 L44 28 H20 Z' fill='#2f4a3e'/><rect x='25' y='28' width='14' height='24' rx='3' fill='#d9a441'/><path d='M32 52 v8' stroke='#3a2b20' stroke-width='4'/></svg>")
with open(os.path.join(OUT, "tips-1.2.1.txt"), "w", encoding="utf-8") as f:
    f.write("""1.2.1 新模组「观星台」已随热更新入驻：观星灯、天河砖与司南基座，择高台以观星月。
天空会随月份与季节流转：三月草长莺飞，六月日高云淡，九月金风送爽，腊月飞雪连天。
按下 /weather rain 或 /season winter 可亲手唤来一场春雨、一场冬雪，观察云层与月相的推移。
夜晚抬头可见闪烁群星、银河与带月海的盈亏月相；清晨与黄昏则有日冕与层叠霞光。
设置里可分别调节「游戏内置光追」与「显卡光追特性」，并自动检测 DLSS / FSR / XeSS。
新增铜导线、云昭电路板、微芯片、闸刀开关、钨丝灯泡、精钢齿轮、工具箱与兰草、向日葵、墨红玫瑰。
右键放置方块、左键破坏；按 E 打开方块图鉴挑选心仪的建材（图鉴内可滚轮翻页）。
热更新只下载变化的文件，校验 SHA-256 后原子替换，失败会自动回滚。
""")
with open(os.path.join(OUT, "motd-1.2.1.txt"), "w", encoding="utf-8") as f:
    f.write("云昭·曦月 1.2.1 · 星河入卷：新模组「观星台」、松风雅集 1.4.0、真实天穹与四时历法已通过热更新送达。\n")
with open(os.path.join(OUT, "patchnotes-1.2.1.txt"), "w", encoding="utf-8") as f:
    f.write("""云昭·曦月 · 星河入卷 1.2.1
========================
【新增模组】观星台 v1.1.0 —— 观星灯、天河砖、司南基座，择高台以观星月
【模组更新】松风雅集 v1.4.0 —— 松风灯亦点缀秋季山脊与雪坡
【真实天穹】太阳日冕与边缘昏暗、带月海与盈亏的月亮、三层闪烁群星与银河、立体层云与卷云、雨后湿地反光与雷暴闪电
【四时历法】12 个月 / 365 天 / 春夏秋冬四季；云量、温度、风速、降水、雪、雾与月相随日期与天气自然推演
【天气指令】/weather clear|cloudy|overcast|rain|thunder|snow|fog|auto、/season spring|summer|autumn|winter、/day、/time
【新增物品】铜导线、云昭电路板、微芯片、闸刀开关、钨丝灯泡、精钢齿轮、工具箱、兰草盆栽、向日葵、墨红玫瑰
【设置增强】显卡自动检测与 DLSS / FSR / XeSS 分档、抗锯齿、画质预设、显示模式（窗口/无边框/独占全屏/全屏）、分辨率、内置光追档位与强度、显卡光追特性
【服务端更新】InkServer 1.2.1（下次启动生效；独立服务端包见《云昭·曦月服务端-1.2.0.zip》）
【热更新机制】增量清单 + SHA-256 校验 + 旧文件自动备份 + 失败整体回滚
""")
with open(os.path.join(OUT, "news-1.2.1.json"), "w", encoding="utf-8") as f:
    f.write('{"title":"星河入卷，四时成章","text":"观星台携观星灯与天河砖入驻云昭·曦月，真实天穹迎来日冕、月相、银河与雨雪雷电；松风雅集 1.4.0 与服务端 1.2.1 同步送达。"}')

# ================= 1.3.1 hot-update content (云昭·曦月 1.3.0 配套增量：手记/卷首语 + 联机服务端 1.3.1)
import shutil as _sh
_srv = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))), "server", "target", "InkServer.jar")
if os.path.isfile(_srv):
    _sh.copyfile(_srv, os.path.join(OUT, "InkServer-1.3.1.jar"))
with open(os.path.join(OUT, "tips-1.3.1.txt"), "w", encoding="utf-8") as f:
    f.write("""1.3.0 修复了中文昵称登录后闪退的问题，并启用更稳的本机自动登录；中文昵称也能正常进入主菜单与世界。
设置 → 画面新增「渲染后端」：自动检测 / OpenGL / Vulkan / DX11 / DX12；当前实装为 OpenGL（手机为 OpenGL ES），选择其他后端会安全回退并在下方说明。
生存模式新增合成台（背包下方）：木镐/石镐/墨铁镐、木剑/石剑/墨铁剑、石斧、墨铁斧、石锄、石铲、火把、盾牌、四件墨铁盔甲与精钢齿轮等 23 条配方。
矿石层：煤、铁、铜、金与墨晶矿脉生成在洞穴附近的岩层中，必须用镐才可采下并掉落材料。
生物会随机刷新在山野间：山鹿温顺、野猪会反击、墨狼会在夜间追击；左键攻击，击败后掉落兽皮、兽肉与墨晶。
电路：铜导线传导、闸刀开关与感应压力板供电、信号灯亮起；放置后用右键扳动开关即可点亮整条线路。
聊天按 Enter 或 T 打开（T 不再多打一个字母）；/mob deer|boar|wolf [距离] 唤来生物，/heal 回满生命。
""")
with open(os.path.join(OUT, "motd-1.3.1.txt"), "w", encoding="utf-8") as f:
    f.write("云昭·曦月 1.3.0 · 百炼成器：渲染后端可选、中文登录加固、工具盔甲与矿石、山野生物、23 条合成与电路都已在你的云昭·曦月就绪。\n")
with open(os.path.join(OUT, "patchnotes-1.3.1.txt"), "w", encoding="utf-8") as f:
    f.write("""云昭·曦月 · 百炼成器 1.3.1（配套 1.3.0）
========================
【登录修复】中文昵称登录/注册后闪退修复：内置 B64 编解码与 PBKDF2 兼容回退（支持 Android 7.0/7.1）、登录切屏全程异常兜底、崩溃日志 logs/crash.log
【渲染后端】设置 → 画面新增「渲染后端」：自动检测 / OpenGL / Vulkan / DX11 / DX12（当前实装 OpenGL / OpenGL ES，其余安全回退并给出说明）；F3 可查看当前后端
【基础工具】木/石/墨铁三档 镐、剑、斧、锄、铲，以及火把、松木盾牌、墨铁头盔/胸甲/护腿/靴子
【矿石矿脉】煤矿石、铁矿石、铜矿石、金矿石、墨晶矿石随洞穴附近岩层成脉生成；须用镐开采并掉落煤/铁锭/铜锭/金锭/墨晶
【山野生物】山鹿、野猪、墨狼在 13–24 格外随机刷新（上限 7）；有生命、护甲减伤、击退、受伤红闪与掉落（兽皮/兽肉/墨晶）
【合成发育】23 条配方：工具、盔甲、火把、盾牌、精钢齿轮、铜导线、云昭电路板、微芯片、闸刀开关、信号灯、感应压力板；生存背包新增分页合成台
【电路进阶】闸刀开关、感应压力板为电源；铜导线/电路板/微芯片/闭合闸刀传导；信号灯与灯泡受电点亮，断线即灭
【细节修复】聊天按 T 不再多输入一个字母，Enter/T 打开、Enter 发送；/mob deer|boar|wolf [距离]、/heal 新指令；生物与联机角色不再被雾染成白影
【模组与文案】观星台 v1.1.0、松风雅集 v1.4.0 随热更新送达，卷首语与每日一帖焕新
【服务端更新】InkServer 1.3.1（下次启动生效；独立服务端包见《云昭·曦月服务端-1.3.0.zip》）
【热更新机制】增量清单 + SHA-256 校验 + 旧文件自动备份 + 失败整体回滚
""")
with open(os.path.join(OUT, "news-1.3.1.json"), "w", encoding="utf-8") as f:
    f.write('{"title":"百炼成器，山野生灵","text":"1.3.0 迎来镐斧锄铲剑、四件盔甲、五种矿石与山鹿野猪墨狼，23 条合成配方与完整电路玩法上线；设置新增渲染后端选择，中文昵称登录闪退已修复。"}')

print("extras ready")
