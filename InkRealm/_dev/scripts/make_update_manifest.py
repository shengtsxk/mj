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
        ("lib/inkrealm-sdk-%s.jar" % version, False),
        ("mods/松风雅集.jar", True),
        ("mods/竹月园林.jar", True),
        ("content/tips.txt", True),
        ("content/motd.txt", True),
        ("content/news.json", True),
    ]

TITLES = {"1.9.0": "1.9.0 灵境大改 · 十一群系", "1.9.1": "1.9.1 山河中枢 · 自动更新 / 账号管理 / 好友面板", "1.9.4": "1.9.4 匠艺新生 · 立体手持 / 挖掘交互 / 弓与箭矢", "1.9.5": "1.9.5 流畅山河 · 零分配渲染 / 光源索引 / 智能绕障", "1.9.6": "1.9.6 清风疾行 · 古城选址缓存 / HUD 零分配文本 / 区块生成加速", "1.9.7": "1.9.7 山岳清流 · 地表/地下分网流式 / 生物单批渲染 / 增量光源索引", "1.9.8": "1.9.8 云岫流光 · 天空深度剔除零过绘 / 世界生成列采样加速 / 安卓多核生成", "1.9.9": "1.9.9 松烟疾影 · 网格零分配建网 / 快照按层拷贝 / 安卓后处理采样减半", "1.10.0": "1.10.0 青竹疾行 · 不透明查表建网 / 生物矩阵缓存 / 血条射线节流", "1.10.1": "1.10.1 清泉疾流 · 洞穴矿脉 y 格点预计算 / 采样器池化 / 灯光着色减负", "1.10.2": "1.10.2 幽谷回响 · 列采样器标量字段 / 埋藏方块前置剔除", "1.10.3": "1.10.3 流光澈影 · 安卓 GPU 着色减负 / 整数次幂乘法链", "1.10.4": "1.10.4 云阶轻履 · 顶点着色减负 / 波浪分支 / 平方距离雾", "1.10.5": "1.10.5 空谷流风 · AO 索引直查 / 建网批量写入 / arraycopy", "1.10.6": "1.10.6 深谷清钟 · 建网拆分单层扫描 / 整段拷贝 / 容量检查内联", "1.10.7": "1.10.7 霜林清响 · 16 位不透明查表直读 / 去方法调用", "1.10.8": "1.10.8 松涛入弦 · 面贴图与 UV 预计算 / AO 查表去重 / 六顶点展开", "1.10.9": "1.10.9 空山新雨 · noise2 梯度查表去分支 / 列梯度预折叠", "1.10.10": "1.10.10 竹露清音 · 可见方块 hash 内联 / 特殊方块分发表 / 面常量外提", "1.10.11": "1.10.11 灵犀热更 · 安卓应用内热更新 / 不再跳转浏览器", "1.10.12": "1.10.12 松风雅乐 · 安卓音乐修复 / 国风合奏重编 / 热更音频同步", "1.10.13": "1.10.13 玄囊玉食 · MC 式 27+9 背包 / 武器耐久 / 体力 / 饱食度"}
NOTES = {
    "1.10.13": [
        "安卓端扣血与电脑端统一：手机轻点生物即发动近战/射箭（轻点方块仍放置），长按也按手指落点方向索敌，与电脑左键共用同一套伤害、攻速、剑横扫无上限、武器耐久与受击/扣血逻辑",
        "两端统一新增 MC 风格坠落伤害：从约 3 格以上高处摔落按落地速度扣血，落入水中或创造/飞行不受伤害",
        "MC 式背包重做：生存模式改为 27 格背包（第 9-35 槽）+ 9 格快捷栏（第 1-9 槽），共 36 格；点击格子拿起/放下、同类合并、异类交换；方块/材料/食物每组最多 64，工具/武器/盔甲/弓每格 1 件；旧存档自动从 9 格扩容到 36 格",
        "彻底修复「用完显示 0」：合成、放置方块、播种、进食、穿戴盔甲、交易、熔炉、拾取掉落全部统一清空耗尽格子为空格，HUD 快捷栏与背包不再绘制 0 数量残影，只有数量大于 1 才显示数字",
        "新增武器耐久：木/桃木剑 80、石剑 131、青铜剑 360、墨铁剑 250、玄铁剑 620、寒铁剑 800、陨铁剑 1020、黄金剑 32、银剑 180、钻石剑 1561、绿宝石剑 1280、钨金剑 2031、猎弓 384；每次剑命中或射箭消耗 1 点耐久，快捷栏/背包/手持预览均显示彩色耐久条，耐久归零武器损毁并清空槽位",
        "新增体力值（0-100）：疾跑、起跳、近战挥砍、射箭、挖掘都会消耗体力；停下约 0.9 秒后开始恢复，饱食度越高恢复越快（11/7/4/1.5 每秒）；体力不足时无法疾跑、攻击或挖掘并提示歇息",
        "新增饱食度（0-20）：吃熟食（面包、熟牛肉、熟猪肉、烤马铃薯、南瓜派、蛋糕、金苹果/附魔金苹果、冰镇凉茶及各色糕点名茶汤饭）增加饱食度；饱食度 ≥16 时每 0.5 秒缓慢回复 0.25 生命并缓慢消耗饱食；饱食度归零后每 4 秒扣 1 点生命；生肉/生粮/野果不回饱食度，只回少量生命",
        "HUD 状态面板升级为生命/饱食/体力/体温四条状态条，并保留护甲与持盾提示；饥饿/寒冷/酷暑/坠落全部走同一 damagePlayer 扣血与护甲减伤流程，安卓与电脑完全一致",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.12": [
        "修复安卓端完全没有背景音乐与音效：APK 打包脚本此前只从核心包解出 fonts/ 与 ui/，漏掉了 audio/ 目录；现已把全部音频资源打包进 APK，并改为非压缩存储确保 Android MediaPlayer / SoundPool 正常读取",
        "安卓热更包同步携带音频：新热更包内置 hotassets/audio/*.ogg，热更重启后由 AndroidPlatform 自动解包到应用私有目录，InkFiles 优先读取热更音频；旧版 1.10.11 APK 点「立即热更新」升级到 1.10.12 也能直接听到新配乐",
        "全新重编两首国风合奏配乐：启动/主菜单《松风入画》84 秒与探索《山河行旅》96 秒；古筝、琵琶、扬琴、钢琴、竹笛、二胡、弦乐群、大提琴、中国大鼓与轻镲分层编配，段落层层推进并带明显恢弘高潮与回落，一启动即播放、循环播放",
        "电脑端与安卓端共用同一套新配乐，桌面端热更新/完整包均已同步；配乐音量仍由「设置 → 音量 → 配乐」控制",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.11": [
        "紧急修复电脑端热更新启动报错 NoClassDefFoundError: inkrealm/sdk/ModContext：增量更新清单补上随版本号变化的 lib/inkrealm-sdk-<版本>.jar（此前漏发导致热更新后桌面端找不到模组 SDK 类）；更新源已补齐该文件，启动器重新检查更新即可自动修复并进入 1.10.11",
        "安卓更新方式改为应用内热更新：点击「立即热更新」后直接在应用内下载新版核心热更包（国内镜像 gh-proxy.com / ghproxy.net 依次回退），不再打开浏览器或跳转 APK 下载页；下载时实时显示进度，完成后自动重启游戏并加载新版本核心",
        "真正的代码热更新：热更包是独立 dex（包含全部 inkrealm 核心/模组 SDK/安卓平台胶水类），由 child-first DexClassLoader 加载，旧 APK 无需重装即可运行新版核心；下载边下边算 SHA-256 并核对大小，原子替换后写入热更新配置（版本号/构建号/哈希）",
        "安全回退与版本衔接：启动时校验热更包哈希与构建号，若损坏、过期或加载异常会自动清理并回退到内置 APK 版本；安装更高版本 APK 后自动忽略旧热更包；热更新后的版本号/构建号按热更包优先，不会重复提示同一更新",
        "后续所有版本（1.10.12 起）都会在 update.json 同时提供 androidHotUrl / androidHotSha256 / androidHotSize / androidHotBuild，安卓端直接应用内热更，账号、存档、资源与设置原样保留；仅当更新源缺少安卓热更包时才回退打开 APK 下载页",
        "本次 1.10.11 APK 是内置热更新客户端的过渡包：从 1.10.10 升级到 1.10.11 仍需下载安装一次 APK，之后全部更新不再跳浏览器；完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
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
    ],
    "1.9.4": [
        "生物行走全面修复：修正模型朝向 180° 反置，所有生物不再倒着走；移动时按转向速度平滑转头，站立时也会缓缓看向附近的玩家",
        "武器等级伤害差异化：木/石/铁/金/银/钻石/绿宝石/钨金及青铜/玄铁/寒铁/陨铁武器各有独立伤害，斧攻速较慢、剑最快，工具本身也有对应伤害",
        "剑横扫目标取消上限：前方扇形范围内的所有生物都会被横扫（伤害 68% 并击退），剑伤害越高横扫半径越大",
        "火把真 3D 立体化升级（世界放置与手持均加粗为石座/木柄/铁箍/火盆/多瓣火焰）；新增移动光源，手持火把/灯笼行走时周围始终被照亮",
        "光照重做：不再靠近才突然变亮，光源亮度与半径大幅提升、平滑过渡，多光源均匀参与着色（桌面最多 9 个、手机 3 个）",
        "按 Minecraft Java 版新增挖掘机制：方块有硬度与工具速度，按住左键/长按屏幕持续挖掘并显示进度条，不同工具速度不同、等级不足不掉落；新增挖掘、拾取、挥剑、射箭等音效",
        "新增弓与箭矢：电脑右键按住蓄力、松开射箭，手机选中弓后点击/长按发射；箭矢受重力下坠、可命中并击退生物、撞上方块碎裂",
        "安卓触屏交互：手指点哪里就选中哪里，轻点放置、长按持续破坏；落点没有方块时不再跳回准星目标，同时支持触屏瞄准射箭",
        "操作：电脑端默认关闭 Y 轴反转（手机保持默认开启），可在设置中单独调整",
        "新增自定义资源包与光影包：用户目录/InkRealm/packs/{resourcepacks,shaderpacks}，首次运行自动生成「青翠草木」资源包与「水墨柔光」「冷月清辉」光影包，设置里实时切换",
        "好友与聊天优化：好友面板定时自动刷新、在线优先排序并显示在线人数；好友与私信支持一键「私信 / 回复」，新增 /r 快捷回复、聊天时间戳与自动换行",
        "安卓自动更新改走国内镜像（gh-proxy.com / ghproxy.net 依次回退），解决国内下载慢或失败的问题；安卓端继续收紧光源扫描与渲染开销",
        "启动即播放古筝/琵琶/扬琴/钢琴国风背景音乐（含高潮段），并补充挖掘、拾取、点击、开关、射箭等完整音效",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.9.5": [
        "光源系统性能重做：每个区块维护稀疏光源索引，照明只读取火把/灯笼/萤石等发光方块，不再反复扫描数百万格；电脑与手机同时受益，灯具多也不会掉帧",
        "零分配渲染优化：生物、村民、远程玩家渲染不再每帧 new 颜色数组；HUD 准星、快捷栏、血条、体温等所有 new Color 改用复用颜色池，大幅降低安卓 GC 卡顿",
        "区块查询加速：主线程加入 64 槽区块缓存，避免每次查询区块都创建 Long 对象；水体排序去除每帧临时数组分配",
        "AI 绕障增强：生物撞到树木/墙角时会沿空闲一侧滑行绕开，不再原地卡住；配合此前的平滑自动转头，跟随与游荡更自然",
        "电路性能：没有任何电路方块时完全跳过每 0.2 秒的电路求解与实体数组分配，普通存档更省电更流畅",
        "修复切换资源包时基准图集 Pixmap 未释放导致的内存泄漏",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.10": [
        "区块建网热路径再打磨（安卓优先，电脑同步受益）：① 可见方块的面着色微变化 hash 不再调用 Noise.hash2，而是用当前区块/当前层的世界坐标项 + x*C1 + 按 id 预计算的种子项直接内联，省去方法调用与重复乘法，且整数运算模 2^32 完全等价；② 火把/床/篝火/压力板/告示牌/向日葵/墨玫瑰/兰盆等特殊方块改用 1 字节分发表 SPECIAL_KIND[id] 一次分发，普通方块不再逐个做 9 次 id 比较；③ 面循环外提 def.luminance / flat / faceTiles，避免每面重复读取字段",
        "同场 10 轮交替基准（MeshBench6，每轮取内部最优）：纯表层建网中位 0.227ms → 0.222ms，完整建网中位 2.058ms → 2.034ms（小幅再快约 1~2%，波动内仍一致正向）；结构上每可见方块减少 3 次乘法/一次 hash2 调用、每普通方块减少 8 次比较",
        "逐位一致：MESHHASH 541dc87b06ad57a4 surfaceVerts=281718 waterVerts=54、GENHASH 6db6e6d6a80775cc（42 区块）、COL_EXACT worst=0.0 与 1.10.9 完全相同",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.9": [
        "世界生成提速（安卓与电脑同步受益，直接加速新地形/出生点生成与后台区块生成线程）：① Noise.noise2 的 8 路 grad() switch 分支改为 G2X/G2Y 线性系数表直接点积，并把重复的 p[p[X]+Y] 置换读取合并为 A/B 两行复用（每次采样少 2 次数组读）；② Noise.Col 列采样器把整列固定的 xf/xf1/zf/zf1 因子直接折叠进 x/z 梯度标量字段，只在 y 晶格切换（每 9~24 层一次）时计算，samplePre 每角由 3 乘 2 加降为 1 乘 2 加，每层每列省 16 次乘法；运算顺序与原式完全一致",
        "实测：气候/高度噪声基准（fbm2/ridged/noise2）36.8ms → 29.5ms（约快 20%）；Noise.Col 连续采样基准 121ms → 113ms（约快 6%）；完整区块生成 3.52ms → 3.34ms/区块（约快 5~8%）",
        "逐位一致：GENHASH 6db6e6d6a80775cc（42 区块）、MESHHASH 541dc87b06ad57a4 surfaceVerts=281718 waterVerts=54、COL_EXACT worst=0.0 与 1.10.8 完全相同",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.8": [
        "区块建网热路径再提速（安卓优先，电脑同步受益）：① BlockDef 新增 faceTiles[6] 预计算面贴图，不再每面调用 tileForFace()；② 图集 UV（u0/u1/vt/vb）按 tile 预计算成表，每面省 2 次整数除法与取模；③ AO 四角侧向遮挡去重：U 方向两个侧格、V 方向两个侧格各只查 1 次，每面遮挡查表由 12 次降到 8 次，结果与原逐位一致；④ 六顶点（0,1,2,2,3,0）写出完全展开，去掉 QUAD[] 间接与 u/v 三元分支，连续写入 54 个 float",
        "同场交替实测：完整区块建网 2.49~2.62ms → 2.23~2.34ms（中位约再快 10~14%）；纯表层 0.33~0.72ms → 0.32~0.51ms；较 1.10.4 基线 3.67~3.79ms 累计快约 40%",
        "逐位一致：MESHHASH 541dc87b06ad57a4 surfaceVerts=281718 waterVerts=54、GENHASH 6db6e6d6a80775cc（42 区块）与 1.10.7 完全相同",
        "安卓后台建网线程与挖/放方块后的局部重建继续变快；完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.7": [
        "不透明方块查表直读（安卓优先，桌面同步受益）：OPAQUE 查表由 512 扩为 65536 项（64KB），建网中埋藏剔除（6 邻域）、面邻剔除与 12 次 AO 采样全部改为 opq[snap[...] & 0xFFFF] 直接读表——16 位掩码下标范围与表长一致，JIT 可消除越界检查，也不再每格多次调用 isOpaque() 做 id>0 与 id<MAX_BLOCKS 双重判断",
        "同场交替实测：完整区块建网（表层+深层）2.76~2.99ms → 2.52~2.70ms（再快约 10~14%）；纯表层 0.44~0.49ms → 0.35~0.44ms；较 1.10.4 基线 3.67~3.79ms 累计已快约 30%",
        "逐位一致：MESHHASH 541dc87b06ad57a4 surfaceVerts=281718 waterVerts=54、GENHASH 6db6e6d6a80775cc 与 1.10.6 完全相同",
        "安卓背景建网线程与挖放方块后的局部重建继续变快；完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.6": [
        "建网深浅层拆分大提速：顶点按方块层 y 递增发射，y<=-2 的方块顶点必然全深、y>=0 必然全浅，只有 y==-1 单层会混合（顶面 y=0.0 归浅层）；现在只扫描这 1 层的顶点，前缀直接整段 System.arraycopy 到深层数组、后缀整段拷贝到表层数组，不再对每区块 7 万级顶点逐个做 y 分类扫描（JFR 显示占建网采样约 13%）",
        "顶点缓冲容量检查内联：每个可见面改为直接比较 op.n + 54 > op.a.length，仅在需要扩容时才调用 ensure()，去掉每面一次方法调用",
        "同场交替实测：完整区块建网（表层+深层）3.06~3.36 ms → 2.68~2.80 ms（再快约 10~15%）；较 1.10.4 基线 3.67~3.79 ms 两轮累计快约 27%",
        "逐位一致：MESHHASH 541dc87b06ad57a4 surfaceVerts=281718 waterVerts=54、GENHASH 6db6e6d6a80775cc 与 1.10.5 完全相同",
        "安卓背景建网线程与挖放方块后的局部重建继续变快；完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.5": [
        "区块建网 AO 遮挡直查（安卓优先，桌面同步受益）：每面 4 个顶点的 12 次 AO 遮挡采样此前逐个走 occl()->snapAt() 的 y 边界判断 + 下标乘法（JFR 显示占建网采样 13% 以上）；本轮按面与角预计算遮挡格在快照中的下标增量（AO_D1/AO_D2/AO_DC），内部层直接 snap[nIdx + delta] 一次读表，仅首尾两层走原边界安全路径，输出逐位一致",
        "四角偏移预计算：把每个面 4 个角的 (x,y,z) 偏移从逐角三目运算/乘法改为静态查找表 CDX/CDY/CDZ",
        "顶点发射批量化：一个面的 6 个顶点由逐顶点 ensure() 改为一次 ensure(54) 后直接写入 Builder 数组，少 5 次容量检查与方法调用；深浅层拆分由逐 float 复制改为 System.arraycopy",
        "同场交替实测：完整区块建网（表层+深层）3.67~3.79ms → 3.14~3.27ms（再快约 14%），纯表层建网 0.48~0.50ms → 0.40~0.43ms（约 14%）",
        "逐位一致校验：MESHHASH 541dc87b06ad57a4 surfaceVerts=281718 waterVerts=54 与 1.10.4 完全相同；安卓背景建网线程与放置/破坏后的局部重建都会更快",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.4": [
        "世界顶点着色器减负（安卓优先，桌面同步受益）：水面双 sin 波浪位移移入 u_wave > 0 的统一分支——不透明地形、生物合批、手持物与描边等批次都以 u_wave=0 使用该着色器，每顶点直接跳过 2 次 sin 与 3 次乘法；只有水面通道仍计算波浪，外观不变",
        "雾计算改平方距离：v_fog 由 1-exp(-(length(p-camPos)*density)²) 改写为 1-exp(-dot(v,v)*density²)，数学等价但每个顶点省下一次 length()（sqrt）；地形视距 6 区块（约 113 区块、180 万顶点/帧）时每帧少算约 360 万次 sin + 180 万次 sqrt",
        "顶点管线通常是手机 GPU 在体素游戏中先撞到的瓶颈（顶点数远大于像素数、且每顶点都要跑 sin/sqrt/exp）；本轮把地形顶点 ALU 从 2 sin + 1 sqrt + 1 exp 降到 1 exp + 1 dot",
        "真实 OpenGL 校验：WORLD_COMPILED=true water=true、LITE_COMPILE sky=true post=true、glError=0；SkyCheck 天空占比 upSky=0.08640625 / downSky=3.4722223E-5 与 1.10.3 一致",
        "逐位一致与全量冒烟保持通过（GENHASH 6db6e6d6a80775cc、MESHHASH 541dc87b06ad57a4、PERF_SMOKE 1-3、WORLD_DEEP_SMOKE、HUD_SMOKE）",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.3": [
        "安卓 GPU 着色减负（天空 + 水面）：GLSL 的 pow(x, N) 在手机 GPU 上走 exp2/log2 超越函数管线，本轮把所有整数次幂全部替换为乘法链——天空：太阳光晕 ^180/^18/^4、月晕 ^120/^10 共 5 次 pow 改为平方链，每天空像素再省 2 次向量 normalize（太阳/月亮方向在 computeEnv 早已归一化）",
        "水面着色器（手机与电脑共用）：菲涅尔 ^3、日高光 ^70、月高光 ^90 与每个点光源的水面反光 ^6 全部改为乘法链，每水面像素省 4 次 pow，每个被照亮的点光源再省 1 次 pow；同时去掉逐像素的 normalize(u_sunDir)",
        "水面与安卓天空合计每帧可省下数百万次超越函数运算，海面、湖面、平原大天空场景的 GPU 片元耗时下降，高分辨率手机帧率更稳",
        "画面一致性：SkyCheck 天空占比 upSky=0.08640625 / downSky=3.4722223E-5 与 1.10.2 完全相同，glError=0；LITE_COMPILE sky=true post=true、WORLD_COMPILED=true water=true",
        "完整的区块生成 / 网格逐位一致与 CPU 冒烟保持通过（GENHASH 6db6e6d6a80775cc、MESHHASH 541dc87b06ad57a4）",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.2": [
        "列采样器标量字段化：Noise.Col 缓存的 8 个格点角 × 3 梯度系数由 float[24] 改为 24 个标量字段，去掉数组头与越界检查、JIT 可直接放进寄存器；实测同场交替单区块世界生成 3.73~3.76ms → 3.49~3.51ms（再快约 6~7%）",
        "建网前置剔除埋藏不透明方块：把「六邻域全是不透明实心方块」的判断提到 BlockDef 读取与火把/床/篝火/告示牌/花草/作物等特殊方块分发链之前，深部约 70% 的岩石格每格只需 1 次数组读 + 6 次不透明查表；所有特殊形状方块均为非不透明，因此输出逐位一致",
        "同场交替实测完整区块建网（表层+深层）4.09~4.16ms → 3.77~3.95ms（再快约 8%）；纯表层表层建网持平（0.52~0.55ms）",
        "逐位一致校验：世界生成 GenHash 6db6e6d6a80775cc（42 区块）、网格 MESHHASH 541dc87b06ad57a4（surfaceVerts=281718 waterVerts=54）、Col 采样对比 worst=0.0 全部与 1.10.1 完全相同",
        "生成列直写区块数组时提升 blocks 数组引用到局部变量，深部每层写入少一次字段重载",
        "安卓端受益：区块生成与背景建网线程耗时再降约 7~8%，新区块加载更顺滑、主线程卡顿更少",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.10.1": [
        "世界生成再提速约 14~22%：深部三组 3D 洞穴/矿脉噪声的 y 格点参数（floor、小数部分、fade 权重）只与 y 有关，现改为每线程预计算一次并由区块全部 256 列共享，每区块省下约 17 万次 floor+fade；列采样器 Col 支持池化复用，生成一个区块不再创建 768 个采样器对象；深部逐层写入直接走列步长写 c.blocks，跳过逐层 Chunk.set 的边界判断",
        "世界生成结果保持逐位一致（42 区块多世界校验 GenHash 6db6e6d6a80775cc，Col 对比 noise3 worst=0.0）；同机对比单区块生成 4.74~4.90ms → 3.76~4.27ms",
        "灯光着色减负（世界 + 水面）：固定光源的闪烁因子 0.90+0.10*sin(t*2.7+i*1.9) 改在 CPU 每帧折进 u_lcol，光源半径倒数 1/r 由新 uniform u_linvr 传入，着色器内每像素每光源去掉一次 sin 三角函数和一次除法；手机最多 3 个移动光源照到地形时，每帧可省数百万次 sin/除法运算，亮度与闪烁节奏保持一致",
        "真实 OpenGL 校验：world/water 着色器编译通过，新增 uniform 全部有效，glError=0；全量冒烟测试通过",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.9.7": [
        "安卓性能大改 · 地下网格按需流式：地表地形全部位于 y≥27，将 y<0 的洞穴/矿层（约占区块 80% 顶点）拆成独立深层网格；地表视角只构建并上传地表层，实测网格构建 12.5ms→4.3ms（约 3 倍），每区块顶点约 8.2 万降到 1.6 万，显存与后台 CPU 同步大降",
        "走入洞穴或低露天度环境时自动补齐周围区块深层网格并绘制，回到地面立即释放深层网格；地下探索/挖矿不丢地形",
        "生物合批渲染：生物、村民、远程玩家、第三人称自身与箭矢的所有方块部件改为每帧烘焙进同一个动态网格，只发 1 次 draw call；此前每个部件单独上传矩阵+绘制，血月 42 只怪时每帧超过 1000 次 draw call；同时加入视锥裁剪跳过镜头背后的生物",
        "光源索引增量更新：放置/破坏火把、灯笼等发光方块时只增删该格条目，不再重新扫描整块 16×428×16（109,568 格），手机放灯不卡顿",
        "网格快照与缓冲复用：回收复用 18×428×18 快照缓冲，地表模式只复制 y≥0 的 128 层（跳过 300 层地下）；网格线程复用顶点草稿缓冲，消除每区块约 10MB 临时分配，减少安卓 GC 卡顿",
        "完整安装包（APK / 桌面端 / 主服务器）发布在 https://github.com/shengtsxk/mj/releases",
    ],
    "1.9.6": [
        "古城选址缓存：cityCenter/cityNear 结果按区域格缓存，HUD 每帧查询不再重复采样噪声；实测 cityNear 单次耗时从约 12.4μs 降到 0.04~0.15μs（约百倍提升），主线程与区块生成同时受益",
        "区块生成加速：一次采样 19×19 共享高度图并复用邻列高度，每区块高度噪声计算从 768 次降到 361 次；气候缓冲区按线程复用，不再每列分配临时对象",
        "安卓 HUD 零分配文本：顶部信息栏、注视方块提示、生命/体温面板、生物血条、快捷栏数量、聊天日志全部按变化缓存，只在数值改动时重建字符串与字形宽度，不再每帧产生大量垃圾对象",
        "安卓触控 UI 优化：虚拟摇杆与全部圆形按钮改用共享颜色常量，每帧不再新建约 25 个 Color 对象；触摸坐标转换复用同一 Vector2",
        "渲染优化：冷色光源（月灯/竹灯/魂火）色相在方块定义中预计算，去掉每帧 toLowerCase 分配；水面半透明排序改为 O(n) 64 桶计数排序，大湖面与远视距不再 O(n²)",
        "杂项优化：粒子更新用下标交换移除代替 Iterator 分配；瞄准/第三人称射线复用 BlockHit 对象；剑横扫目标列表复用；世界类型小写串与时辰文本缓存；区块生成调度扫描节流为每 4 帧一次，减少 Long 装箱",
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

hot_src = os.path.join(rel, "android", "inkrealm-hot.jar")
if not os.path.isfile(hot_src):
    raise SystemExit("missing Android hot-update jar: %s (run build-apk.sh first)" % hot_src)
hot_dst = os.path.join(out, "files", "android", "inkrealm-hot.jar")
os.makedirs(os.path.dirname(hot_dst), exist_ok=True)
shutil.copyfile(hot_src, hot_dst)
with open(hot_dst, "rb") as f:
    hot_data = f.read()
hot_sha = hashlib.sha256(hot_data).hexdigest()
hot_size = len(hot_data)
_build = _read_build()

manifest = {
    "version": version,
    "build": _build,
    "title": TITLES.get(version, "墨境 " + version),
    "releasedAt": time.strftime("%Y-%m-%d"),
    "notes": NOTES.get(version, ["墨境 %s 更新" % version]),
    "downloadUrl": "https://github.com/shengtsxk/mj/releases/latest/download/InkRealm-Desktop.zip",
    "apkUrl": "https://github.com/shengtsxk/mj/releases/latest/download/InkRealm.apk",
    "androidHotUrl": "https://raw.githubusercontent.com/shengtsxk/mj/main/update/files/android/inkrealm-hot.jar",
    "androidHotSha256": hot_sha,
    "androidHotSize": hot_size,
    "androidHotVersion": version,
    "androidHotBuild": _build,
    "files": entries,
}
with io.open(os.path.join(out, "update.json"), "w", encoding="utf-8") as f:
    json.dump(manifest, f, ensure_ascii=False, indent=2)
    f.write("\n")
print("UPDATE_FEED_READY", out, "version", version, "files", len(entries), "bytes", sum(e["size"] for e in entries), "androidHot", hot_size, hot_sha[:16])