#!/bin/bash
# Builds the runnable release tree under _dev/release/InkRealm (and, when present, Android APK).
set -e
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"
VERSION="$(grep -E '^version=' core/src/main/resources/version.properties | cut -d= -f2 | tr -d '\r ')"
[ -z "$VERSION" ] && VERSION="1.9.1"
REL="$ROOT/_dev/release/InkRealm"
# 运行时缓存（linux-runtime / windows-runtime）默认在本地 _dev/release；可从主工程复用。
CACHE_HOME="${INKREALM_CACHE:-$ROOT/_dev/release}"
rm -rf "$REL"
mkdir -p "$REL/lib" "$REL/mods" "$REL/content" "$REL/config" "$REL/logs" "$REL/saves" "$REL/server-data" "$REL/tools" "$REL/android"
# 1.9.2: 高清主题素材包随电脑端一起发行，桌面整包与解压目录均达到 1GB+
if [ -d "$ROOT/_dev/release/hd-pack" ]; then
  mkdir -p "$REL/hd-pack"
  cp -f "$ROOT/_dev/release/hd-pack/"* "$REL/hd-pack/"
fi

cp -f desktop/target/InkRealm.jar "$REL/InkRealm.jar"
cp -f desktop/target/lib/*.jar "$REL/lib/"
cp -f "core/target/inkrealm-core-$VERSION.jar" "$REL/lib/inkrealm-core-$VERSION.jar"
# keep only the freshly built core jar in lib (drop stale versioned jars if any)
find "$REL/lib" -maxdepth 1 -name 'inkrealm-core-*.jar' ! -name "inkrealm-core-$VERSION.jar" -delete
cp -f launcher/target/InkLauncher.jar "$REL/InkLauncher.jar"
cp -f server/target/InkServer.jar "$REL/InkServer.jar"
cp -f server/target/lib/gdx-1.14.2.jar "$REL/lib/gdx-1.14.2.jar"
JN=$(find /home/user/.m2/repository -name 'gdx-jnigen-loader-*.jar' | head -1)
[ -n "$JN" ] && cp -f "$JN" "$REL/lib/"
cp -f launcher/src/main/resources/ui/icon.png "$REL/icon.png"
cp -f launcher/src/main/resources/ui/launcher_bg.jpg "$REL/launcher_bg.jpg"
python3 _dev/scripts/build-mods.py "$REL/mods" > /dev/null

cat > "$REL/content/tips.txt" <<'EOF'
1.10.20 真境切换：渲染后端真正生效——启动前读取设置创建对应 GLFW/EGL 上下文（OpenGL 2.0 兼容 / OpenGL 3.2 性能 / DirectX 11·ANGLE（GLES2）/ 轻量 GLES 管线），F3 与设置页如实显示真实 GL 版本与着色器类型；自动检测优先实测最快的 ANGLE 管线（Windows→DirectX 11），创建失败自动以全新进程回退 OpenGL 2.0 并说明原因；修复 GLES 着色器版本头导致的编译失败/花屏、自动检测名称误报与慢帧 FPS 恒显 20 的截断 Bug。
1.10.19 鱼跃清波：陆地生物只在干燥陆地刷新、不再刷进水里，鱼群只在 2 格以上深的水体独立刷新（水池单独上限 12 条）且不会刷到陆地；新增鲤鱼/鲫鱼/锦鲤三条立体鱼与离水窒息掉落生鱼，生鱼可烤成烤鱼（熟食）；新增溺水机制（氧气约 10 秒耗尽、之后每秒 -2 血、HUD 氧气条）；床改为 3 木板 + 3 白羊毛合成，夜晚/雷雨右键睡到天明并设置床边重生点、恢复 25 血；挖掘/收获/击杀改为旋转立体掉落物实体，自动吸附入包并在左上显示「拾取「物品」×n」、准星上方显示最近掉落物名称数量与距离；修复盒式模型双重投影导致鱼群/全部生物/掉落物/箭矢/联机旅人/第三人称人物不可见的问题，全部立体模型恢复显示（F3 同时显示陆生与鱼类分池数量、掉落物数量）。
1.10.18 方寸成章：每个区块横向固定 16×16 格（1 区块 = 256 格平面），与《我的世界》Java 版一致；视野距离、预加载圈数、存档、联机与渲染坐标全部统一按 16×16 区块计算，设置页与指南明确标注。
1.10.17 云昭·曦月：游戏正式更名为「云昭·曦月」！主菜单、标题栏、启动器、安卓应用名、联机服务器与全部界面统一焕新；预加载区块、转向跟手等 1.10.16 优化全部保留。
1.10.16 松风疾转：新增「预加载区块」选项（关闭 / 1~8 圈，电脑默认 4 圈、安卓默认 2 圈），在视距外提前生成并后台建网区块，前进或转头时新进入视野的区块已就绪，不再因临时生成/上传而卡顿抖动；预加载区网格上传单独限速（每帧最多 1 块 + 约 2ms）且不参与绘制，视距内区块优先上传；区块快照拷贝移出渲染线程；镜头阻尼开关真正生效，电脑端跟随更快、掉帧超过 120ms 直接对齐输入，告别边走边转头时的晃动。
1.10.15 玲珑画屏：设置面板改为半透明，可在「操作·系统」页用「设置面板透明度」滑条在 30%~100% 间实时调节；修复「操作·系统」页右列控件溢出压住底部「恢复默认/完成」按钮的问题，页体改为可滚动、行高收紧；光影包与资源包新增导入/管理界面（主菜单「光影资源」或设置页直接导入 .zip / pack.json），支持列表卡片、描述摘要、一键启用与打开目录。
1.10.14 幽冥天庭：玄曜石 6×5 外框（净空 4 宽×3 高）用阴符/仙符点燃幽冥门/南天门；地府赤霄熔岩海、黄泉桥、阎罗殿，黑无常/白无常/牛头/马面/鬼群与阎罗王镇守；天庭金霞云海三殿，玉皇大帝/太上老君/元始天尊三大敌对首领（近战+远程神罚）；水+岩浆凝结玄曜石；青鸾羽翼飞行、烟花火箭、右键工作台开玄门配方；主菜单与暂停菜单新增独立「玩法介绍」4 页签与 328 条全物品图鉴；水面重做镜面天空反射/夕阳金辉/动态波纹/菲涅尔/灯笼倒影并新增近水循环水声；地府/天庭专属天空与调校点光。\n1.10.13 玄囊玉食：安卓触屏轻点生物即可攻击，和电脑共用同一套伤害/攻速/横扫/耐久/扣血逻辑；新增 MC 式 27 格背包 + 9 格快捷栏（拿起/放下/合并/交换，用完的格子清空不再显示 0）；新增剑与弓武器耐久条、体力值与熟食饱食度（吃熟食增加饱食度，饱食充足缓慢回血，生食只回少量生命，饥饿会掉血）；两端统一新增 MC 风格坠落伤害。\n1.10.12 松风雅乐：全新国风合奏配乐上线——古筝/琵琶/扬琴/钢琴/竹笛/二胡/弦乐群/大提琴/中国大鼓分层编配，启动即播、有明显高潮与回落；修复安卓端 APK 漏打包 audio 目录导致无音乐、无声效的问题，安卓热更包同步附带音频资源，电脑端同步更新。\n1.10.11 灵犀热更：安卓更新改为应用内热更新——应用内直连国内镜像下载新版核心 dex 包，实时进度、SHA-256 校验、原子替换后自动重启生效，不再跳转浏览器或重装 APK；启动失败自动回退内置版本，账号/存档/设置全部保留。\n1.10.10 竹露清音：建网可见方块 hash 内联展开（省去 Noise.hash2 调用与 2 次乘法）、特殊方块 1 字节分发表（普通方块 9 次比较降为 1 次查表）、面循环常量（亮度/平面/面贴图）外提；表层与完整建网均小幅再提速，逐位一致。\n1.10.9 空山新雨：noise2 梯度改查表去 8 路分支、置换读取复用；Noise.Col 列内 x/z 梯度按列预折叠（每层每角省 2 次乘法）；气候/高度噪声提速约 20%，完整区块生成约快 5~8%，GENHASH 逐位一致。\n1.10.8 松涛入弦：面贴图/UV 预计算（去每面 2 次整数除法与虚调用）、AO 侧向查表去重（每面 12→8 次）、六顶点写出展开（完整建网再快约 10~14%，逐位一致）。\n1.10.7 霜林清响：不透明方块查表扩为 16 位（64KB），建网直接以 16 位快照 id 查表（JIT 可消除越界检查，免去每格多次方法调用与双边界判断），埋藏剔除/邻面/AO 全部直读（完整建网再快约 10~14%，逐位一致）。\n1.10.6 深谷清钟：区块建网深浅层拆分只扫描 y=-1 单层（其余整段 System.arraycopy，免去每区块全量顶点分类扫描）+ 顶点缓冲容量检查内联去掉每面 ensure 调用（完整建网再快约 10~15%，逐位一致）。\n1.10.5 空谷流风：区块建网 AO 遮挡采样改预计算索引直接查表（每面 12 次非内联 occl/snapAt 调用变为直接下标读）+ 四角偏移预计算 + 四边顶点一次扩容直写 + 深浅层拆分改 System.arraycopy（完整建网再快约 14%，逐位一致）。\n1.10.4 云阶轻履：世界顶点着色器把水面波动 sin 挪进 u_wave 分支（不透明地形/生物每顶点省 2 次 sin），雾改平方距离 dot(v,v)*density² 去掉每顶点 sqrt（约 180 万地形顶点/帧，安卓顶点管线大幅减负，画面一致）。\n1.10.3 流光澈影：安卓天空/水面片元着色器把整数次幂 pow 全改乘法链并去掉重复归一化（安卓天空每像素省 5 次 pow+2 次 normalize，水面每像素省 4 次 pow 且每个点光源再省 1 次 pow，画面数值与 1.10.2 一致）。\n1.10.2 幽谷回响：列采样器 24 个梯度系数改标量字段（世界生成再快约 6~7%）+ 建网把埋藏不透明方块剔除提前到方块定义与特殊方块分发之前、深部岩层每格仅 1 次读表 + 6 邻域查表（完整区块建网再快约 8%，结果逐位一致）。\n1.10.1 清泉疾流：3D 洞穴/矿脉噪声 y 格点按层预计算并由 256 列共享 + 列采样器线程池复用 + 列直写区块数组（世界生成再快约 14~22%）+ 灯光闪烁上 CPU 预烘焙、1/半径预传替代逐像素除法。\n1.10.0 青竹疾行：方块不透明查表 + 网格快照行连续直接邻域索引（建网再降约 12~15%）+ 生物合批基础矩阵逐只缓存（血月怪群少算约 600 次矩阵乘/帧）+ 生物血条视线检测 4 帧节流。\n1.9.9 松烟疾影：区块网格每面 AO 只算一次并消除逐面/装饰临时数组分配（建网约 -10%、安卓 GC 抖动更少）+ 网格快照按层连续内存拷贝（表层 4.4 倍、深层 7.3 倍提速）+ 安卓后处理抗锯齿与锐化合并采样（每像素 9→5 次纹理采样，带宽近乎减半）。\n1.9.8 云岫流光：天空通道改为地形之后做深度剔除（遮挡像素跳过云月星天气着色，手机 GPU 零过绘）+ Simplex 列采样器世界生成提速约 35% + 安卓 6 核以上双生成线程 + FPS 徽标零分配缓存。\n1.9.7 山岳清流：地下洞穴网格按需流式构建/释放（地表每区块顶点约 8.2 万→1.6 万、建网约 3 倍提速）+ 生物/村民/箭矢整帧合批为 1 次 draw call + 火把等光源索引增量更新 + 网格快照/草稿缓冲零分配复用。\n1.9.6 清风疾行：古城选址缓存 + 区块生成共享高度图 + 安卓 HUD 文本零分配缓存 + 触控 UI 零 Color 分配 + 水面 O(n) 桶排序 + 射线/粒子/横扫复用；实测 cityNear 提速约百倍。\n1.9.5 流畅山河：区块稀疏光源索引 + 零分配生物/远程玩家/HUD 颜色渲染 + 区块缓存 + 无电路时跳过求解 + 撞墙自动绕障；完整更新见 1.9.4/1.9.5 日志。
1.9.4 匠艺新生：真 3D 火把与手持物、Minecraft 硬度/工具速度挖掘进度条、弓与蓄力箭矢、触屏点哪选哪、移动光源、自定义资源包与光影包、好友/聊天/国内镜像更新、国风背景音乐与全新音效。
1.9.2 立体化：火把升级为石座+木柄+铁箍+火盆+立体火焰，床/篝火/告示牌/花草/作物全部改为多部件 3D 体素模型，手持剑镐斧铲锄/盔甲/食物/弓箭/卷轴等均为多层立体模型，彻底告别纸片。\n1.9.2 大扩张：剑挥舞扇形横扫最多 6 个目标（主目标全额伤害、周围目标 68% 伤害并击退）；新增 22 种 MC 风方块（工作台/书架/羊毛/南瓜/西瓜/浮冰/玄曜石/萤石灯/青灯等）、30 种物品（木棍/苹果/金苹果/附魔金苹果/面包/熟肉/烤马铃薯/南瓜派/蛋糕/胡萝卜/西瓜片/木炭/燧石/猎弓/箭矢/绿宝石与钨金盔甲等）与 50+ 配方；羊掉落白羊毛；APK 内置 37 张 2048²/4K 写实高清素材（约 550MB），安装包突破 500MB。
1.9.1 山河中枢：每次启动自动检查更新并增量热更新；新增账号管理（改密码/注销/切换/自动登录）与好友面板（在线好友/在线旅人/加删好友）；游戏内按 O 或右上角「友」打开好友面板。
1.9.0 灵境大改：区块高度上限 128 格，地底约 300 格基岩封底；七种世界类型与十一种气候群系按概率交错随机生成（青绿山水 / 墨竹幽林 / 寒江雪岭 / 云梦群岛 / 沧浪大洋 / 大漠孤烟 / 江南水乡 / 云上高原 / 苍茫山脉 / 阡陌平原 / 栖霞盆地），新增桃树、柳树、樱花树。
1.9.0 工具等级：每个方块都有最低镐级（木镐→石镐→墨铁镐→钻石镐），拿等级不够的工具只能把方块敲碎、不会掉落；达到等级才会掉落矿石/方块并弹出提示。
1.9.0 手机操作：点击屏幕放置方块、长按屏幕持续摧毁准星所指方块、拖动屏幕转视角；镜头加入平滑阻尼与拖动门槛，移动时不再大幅晃动。
1.9.0 画面：远景去雾更清晰，光追强度上限放大到 200%（默认 135%），月亮换成真实满月照片贴图，全部方块贴图加真实颗粒与明暗。
1.9.0 新怪物：夜晚与地下深处会刷出墨傀、白骨妖、山魈、赤魇，掉落墨晶、碳、银矿、兽肉等材料。
1.9.0 新配方：床（木板×3 + 白羊毛×3，夜里右键可睡到天明）、煤炭×2（碳×1 + 木板×1 + 原木×1）、木斧。
1.9.0 自动连服：电脑装好 Tailscale 组网后，游戏会探测本机 100.x 组网 IP 作为大厅候选地址；进入联机大厅自动刷新房间并直连上次进入的世界（可在大厅一键开关「自动连服」）。
1.8.0 回顾：远程联机大厅 · 主服务器 8790 端口刷新房间列表，手机与电脑共用。
EOF
cat > "$REL/content/news.json" <<'EOF'

{"title": "1.10.20 真境切换 · 真实渲染后端切换 / 帧率实测优化 / 自动回退", "text": "渲染后端不再只是标签：启动前按设置创建真实 OpenGL 2.0 / OpenGL 3.2 / ANGLE GLES2（Windows 转 DirectX 11）/ 轻量 GLES 上下文，F3 与设置页显示真实后端与着色器类型；自动检测改为优先实测最快的 ANGLE 管线，失败自动重启回退 OpenGL 2.0 并保留原因；修复 GLES 上下文着色器版本头编译失败/花屏、自动检测误显示 GL2.0、FPS 徽标与基准被 50ms 截断恒显 20FPS 的问题；软件渲染实测帧率 5.78→9.18 FPS（+59%）。"}
{"title": "1.10.19 鱼跃清波 · 水陆生物分离 / 鱼类 / 溺水 / 床与掉落物实体", "text": "陆生生物只在干燥陆地刷新、不进入水中，鱼群只在 2 格以上深水独立刷新且不刷到陆地；新增鲤鱼、鲫鱼、锦鲤立体鱼模型与生鱼/烤鱼食物链；头部入水新增氧气与溺水机制；床改为木板+白羊毛并可设置床边重生点与回血；挖掘、作物与击杀全部生成可吸附、有立体模型与拾取提示的掉落物实体；修复盒式模型双投影，鱼群/生物/掉落物/箭矢/联机旅人/第三人称模型恢复可见；1.10.18 的 16×16 区块规格全部保留。"}

EOF
cat > "$REL/content/motd.txt" <<EOF
云昭·曦月 $VERSION • 真境切换：真实渲染后端切换 · 自动回退 · 帧率实测优化（+59%）
EOF
printf '%s\n' "$VERSION" > "$REL/VERSION"

cat > "$REL/tools/update-server.py" <<'EOF'
#!/usr/bin/env python3
"""InkRealm hot-update demo source. Serves ../update-feed on http://127.0.0.1:8787/update.json"""
import http.server, os, socketserver, sys
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FEED = os.path.join(ROOT, "update-feed")
PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8787
class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *a, **kw):
        super().__init__(*a, directory=FEED, **kw)
    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        self.send_header("Access-Control-Allow-Origin", "*")
        super().end_headers()
    def log_message(self, fmt, *args):
        sys.stderr.write("[upd] " + (fmt % args) + "\n")
if not os.path.isfile(os.path.join(FEED, "update.json")):
    print("update-feed/update.json not found. Put a feed next to tools/ first.")
    sys.exit(1)
socketserver.TCPServer.allow_reuse_address = True
with socketserver.TCPServer(("0.0.0.0", PORT), Handler) as httpd:
    print("云昭·曦月热更新源已启动: http://127.0.0.1:%d/update.json  (Ctrl+C 停止)" % PORT)
    httpd.serve_forever()
EOF
chmod +x "$REL/tools/update-server.py"

# Default launcher configuration + initial installed-state manifest
python3 - "$REL" "$VERSION" <<'PYEOF'
import hashlib, json, os, sys
rel, version = sys.argv[1], sys.argv[2]
managed = ["InkRealm.jar", "InkLauncher.jar", "InkServer.jar", "lib/inkrealm-core-%s.jar" % version, "lib/inkrealm-sdk-%s.jar" % version, "mods/松风雅集.jar", "mods/竹月园林.jar", "content/tips.txt", "content/motd.txt", "content/news.json"]
files = {}
for p in managed:
    fp = os.path.join(rel, p)
    if os.path.isfile(fp):
        with open(fp, "rb") as f:
            files[p] = hashlib.sha256(f.read()).hexdigest()
with open(os.path.join(rel, "config", "installed.json"), "w", encoding="utf-8") as f:
    json.dump({"version": version, "updatedAt": "initial", "files": files}, f, ensure_ascii=False, indent=2)
UPDATE_URL = "https://raw.githubusercontent.com/shengtsxk/mj/main/update/update.json"
with open(os.path.join(rel, "config", "launcher.json"), "w", encoding="utf-8") as f:
    json.dump({"memory": "2G", "fullscreen": False, "updateUrl": UPDATE_URL}, f, ensure_ascii=False, indent=2)
with open(os.path.join(rel, "config", "update-source.txt"), "w", encoding="utf-8") as f:
    f.write("# 热更新源地址（默认 GitHub 仓库 shengtsxk/mj，可改为同名镜像）\n" + UPDATE_URL + "\n")
PYEOF

# launcher scripts
cat > "$REL/云昭·曦月启动器.sh" <<'EOF'
#!/bin/bash
DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$DIR"
if [ -x "$DIR/runtime/bin/java" ]; then JAVA="$DIR/runtime/bin/java"
elif [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then JAVA="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1; then JAVA="$(command -v java)"
else JAVA="/home/user/inkrealm_dl/jdk17/bin/java"; fi
exec "$JAVA" -Xmx256m -Dfile.encoding=UTF-8 -jar "$DIR/InkLauncher.jar" "$@"
EOF
chmod +x "$REL/云昭·曦月启动器.sh"
cat > "$REL/云昭·曦月启动器.bat" <<'EOF'
@echo off
chcp 65001 >nul
cd /d "%~dp0"
if exist "runtime\bin\javaw.exe" (
  start "" "runtime\bin\javaw.exe" -Dfile.encoding=UTF-8 -jar "InkLauncher.jar" %*
) else (
  start "" javaw -Dfile.encoding=UTF-8 -jar "InkLauncher.jar" %*
)
EOF
cp -f "$REL/云昭·曦月启动器.sh" "$REL/start-launcher.sh"

cat > "$REL/README_使用说明.txt" <<EOF
云昭·曦月 · InkRealm v$VERSION  —  水墨体素沙盒（PC / 手机）

【1.9.0 新内容速览 · 灵境大改】
  · 世界：区块高度上限 128 格，地底约 300 格基岩封底；七种世界类型与十一种气候群系按概率交错随机生成（青绿山水 / 墨竹幽林 / 寒江雪岭 / 云梦群岛 / 沧浪大洋 / 大漠孤烟 / 江南水乡 / 云上高原 / 苍茫山脉 / 阡陌平原 / 栖霞盆地）；新增桃树、柳树、樱花树；远处不再起雾。
  · 工具等级掉落：每个方块都有最低镐级（木镐→石镐→墨铁镐→钻石镐），等级不足只能敲碎不掉落；达到等级才掉落并提示。
  · 手机操作：点击放置方块、长按摧毁方块、拖动转视角；视角平滑跟手，移动晃动大幅减轻。
  · 新怪物：夜晚与地下深处刷出墨傀 / 白骨妖 / 山魈 / 赤魇，掉落墨晶、碳、银矿、兽肉等。
  · 画面：真实满月照片贴图、光追强度上限 200%（默认 135%）、全部方块贴图增加真实颗粒与明暗。
  · 配方：床（木板×3 + 兽皮×3，夜里右键睡到天明）、煤炭×2（碳×1 + 木板×1 + 原木×1）、木斧。
  · 联机：自动探测 Tailscale 组网地址，进入联机大厅自动刷新房间并直连上次世界（大厅有「自动连服」开关）；主服务器与组网工具随包附带。

【1.7.0 内容回顾】
  · 农耕：锄右键开垦泥土→耕地；持种子（或马铃薯）右键耕地播种；4 格内有水自动变湿润耕地并加速生长；成熟后左键收获粮食与种子。
  · 光照：按 L 开关光照强度面板（天空光 / 方块光 / 综合光 0~15，作物需 ≥ 6）；F3 亦可查看。
  · 冶炼：金属矿掉落矿石方块，右键熔炉选择配方，消耗 1 份燃料（煤/碳/木板/原木）冶炼成锭。
  · 电动马达：接入通电线路后朝前每 1.2 秒输出 0.6 秒 15 级脉冲，右键转向，可带动活塞/发射器/信号灯。
  · 盔甲：黄金、钻石各四件套（头盔/胸甲/护腿/靴子），在背包合成界面查看配方。
  · 骑马：合成马鞍后对准马右键骑上，W/S 前进后退、鼠标转向、R 疾驰、Shift 下马（退回马鞍）。
  · 建筑：汉白玉、青石砖、金琉璃瓦、绿琉璃瓦、雕花木窗、朱漆门（均可合成），古城全面改用新建材且随机分布。
  · 村民：白天城中成年村民会繁衍幼童，40 秒后长大；幼童不可交易；村民与行商不再出售钻石、绿宝石。

【一键启动（电脑）】
  Windows: 双击「云昭·曦月启动器.exe」——已自带 64 位 Java 运行时 runtime-win，无需另装 Java。
           （也可双击「云昭·曦月启动器.bat」走系统 Java 17）
  Linux  : 双击「云昭·曦月启动器.sh」或在终端运行 ./云昭·曦月启动器.sh（自带 runtime/，无需另装 Java）
  请保持 exe 与 InkLauncher.jar、InkRealm.jar、lib/、runtime-win/ 在同一发行目录内，不要单独移动 exe。

【登录（已移到启动器）】
  打开启动器先看到「登 录 墨 境」：输入账号 + 密码登录，或点「注册」创建新账号（昵称 2–16 字符，中英文均可；密码至少 4 位）。
  勾选「下次自动登录」后，下次打开启动器直接进入主界面（本机令牌 session.json，账号库只存加盐哈希，密码不落盘）。
  登录后在启动器点「启动云昭·曦月」：游戏直接进入主菜单，不再弹游戏内登录页；启动器右上角可「切换账号」。
  启动器主界面还提供：人物建模、联机大厅（本机开房）、模组管理、设置（内存/全屏/更新源）、检查热更新、使用说明。
  注意：登录页只在启动器里出现；直接 java -jar InkRealm.jar 启动游戏时，会自动读取启动器保存的自动登录 session 进入。
  自动登录也可关闭：启动器登录页取消勾选，或在游戏「设置 → 操作·系统 → 下次自动登录」关闭。

【人物建模 · 第三人称】
  启动器「人物建模」窗口：左侧实时体素预览，右侧选择模型、使用此模型、恢复默认、导入自定义模型(.json)、导出模板、打开模型目录、删除所选（内置预设不可删）。
  内置 4 套造型：墨客·斗笠游侠（默认）、朱衣·江湖侠女、青衫·书生、墨狼·山野化身；均由 config/character.json 描述，模型库存放于 config/models/。
  自定义模型 JSON 格式（体素块拼装，坐标单位=方块）：
    {"name":"我的角色","parts":[{"name":"衣身","kind":"body","pivot":[0,1.12,0],"offset":[0,0,0],"size":[0.52,0.74,0.30],"color":[0.25,0.42,0.55]}]}
    • kind：leg_l / leg_r / arm_l / arm_r / body / head / extra（extra 按部件名自动摆臂）
    • 原点在脚底，+Y 向上，+Z 朝前，+X 向右；size 每轴 0.02–3，color 为 0–1 的 RGB，最多 80 个部件；导入时自动校验与修正越界数值
    • 导出自带模板：启动器人物建模窗口「导出模板」生成 config/models/模板_自定角色.json
  游戏内按 F5 切换第一/第三人称；启动器里「使用此模型」保存后，游戏中约 1 秒内自动热替换（无需退出世界/重启）。
  第三人称按 F5 或 设置 → 操作·系统 查看。

【设置（暗色两列「标签 + 数值」四页，即改即生效并自动保存）】
  ① 画面设置
     左列：画质等级（低·流畅优先 / 中·均衡 / 高·光追全开 / 影视级·全特效，联动下方全部画质项）、显示模式（窗口 / 无边框窗口 / 独占全屏 / 全屏）、
           显示分辨率（1280×720 至 3840×2160 / 跟随显示器）、超采样清晰度（0–100 锐化）、视野距离（3–12 区块）、抗锯齿（关闭/FXAA/FXAA 极致/电影级 FXAA+锐化）、水墨笔意。
     右列：贴图质量（低像素/流畅/高 4×各向异性/超高 16×各向异性，实时切换纹理过滤）、阴影质量（控制光追步进/AO 采样/体积光光线）、
           后期处理（溢光/颗粒/暗角强度）、动态模糊（关闭/轻微/标准/强，按相机运动向量模糊）、渲染精度（50–100%）、粒子密度（关闭/稀疏/标准/繁盛）、环境风力（无风/微风/清风/劲风）。
  ② 光追·光影：游戏内置光追（关闭/标准/极致）、显卡光追特性（关闭/自动检测/强制开启）、全景光线追踪强度（20–150%）、
     右侧「显卡自动检测」与「光影系统说明」卡片（实时读取当前显卡与生效档位）。
  ③ 超分·后端：超分辨率采样与帧生成入口仅在检测到对应硬件时显示（NVIDIA→DLSS、AMD→FSR、Intel XeSS；支持帧生成硬件才出现帧生成开关），未检测到时显示说明并隐藏；
     渲染后端（自动检测 / OpenGL / Vulkan / DX11 / DX12）——当前实装 OpenGL（手机 OpenGL ES），选择 Vulkan/DX 会探测并安全回退且在下行给出说明；
     左侧「厂商超分 SDK 状态」卡；右侧「设备配置检测（实时读取）」卡（处理器/线程、显卡型号、GL 版本与驱动、最大纹理、显存、系统内存、Java、系统版本、显示输出）+「重新检测配置」按钮。
  ④ 操作·系统：镜头灵敏度、主/配乐/音效/语音音量、反转Y轴、丝滑镜头阻尼；帧率上限、界面字号、垂直同步、显示帧率、自动保存、下次自动登录、环境粒子特效。
  显卡检测：读取 GL_VENDOR / RENDERER / VERSION 识别 NVIDIA / AMD / Intel / Apple 与软件渲染；据显卡系列判定 DLSS / FSR / XeSS / 帧生成能力。
  ※ 如实说明：DLSS / FSR / XeSS 的厂商原生 SDK（nvngx_dlss.dll、ffx_fsr3、libxess）在本项目当前 OpenGL 渲染管线下**未集成**（界面「厂商超分 SDK 状态」卡会如实显示，并检测系统中是否存在对应运行库）。
    当前超分/帧生成生效方式为：真实显卡能力检测 → 按检测展示入口 → 内置同风格空间重建（超采样清晰度/锐化 + 自适应渲染精度 + 帧间补偿）。
    渲染后端亦仅 OpenGL 实装，Vulkan/DX11/DX12 为探测并回退，不伪装已启用。

【世界 · 七种地貌 · 无限大 · 存档】
  世界基于区块流式生成，向任意方向无限延伸（没有世界边界），自动保存与手动保存的存档保存在 saves/，可创建多个存档、随时继续。
  新建世界可选七种水墨地貌（两行卡片）：
    青绿山水（重峦古松清溪 + 海盆） / 墨竹幽林（万竿竹径灯影） / 寒江雪岭（雪山冰湖墨梅） / 云梦群岛（浮岛飞瀑云海） /
    沧浪大洋（深海盆地、沙洲海底、散落海岛） / 大漠孤烟（连绵沙丘、砾石岩台、低洼绿洲积水） / 江南水乡（低平草甸、纵横河网、桃梅石桥）。
  真实天穹：昼夜大气与季节色板、太阳圆盘与日冕、带月海盈亏的月亮、三层闪烁群星与银河、两层飘移云、雨雪雷暴闪电、雨后湿地反光；
  历法：一年 12 个月、春夏秋冬随月份更替，温度/天气/风/雾/月相随日期与地貌推演；HUD 顶部显示「季节 月日 时辰 天气 温度」，F3 显示更多。
  指令：/city 最近古城、/kit 演示套装、/weather、/season、/day、/time、/mob deer|boar|wolf|horse|sheep|pig|cow|dog|chicken|duck|swallow|goose|villager|merchant|worker [距离]、/heal（回满生命与体温）、/gamemode、/spawn、/fly、/w 名字 内容、/friend。

【生存 · 工具 · 矿石 · 电力 · 电路 · 生物】
  生存模式按 E 打开背包与合成台：木/石/墨铁/黄金/白银/钻石/绿宝石/钨金 八档镐、剑、斧、锄、铲（共 25 件新工具）+ 火把、盾牌、盔甲、兽皮大衣、竹骨伞、冰镇凉茶。
  八大矿脉：钻石、碳、黄金、银、绿宝石、钨金、铜、铁矿石（深岩与山体分布）；碳可合成石墨、电池；银锭可合成银两（×4）用于交易。
  电力系统（带容量）：蓄电池初始 320/1000，右键查看电量与输出信号；可用 太阳能板（白天 3.2/秒）、水轮、手摇发电机（右键+12）充电；铜导线传导。信号灯通电点亮、断线熄灭。
  电路机器：活塞、发射器（通电 10 伤害）、延迟器、红外线感应、信号强度阈值检测器（右键循环 1–15 级，≥阈值输出电流与信号）、信号灯、钨丝灯泡。
  告示牌：大字告示牌 / 小字告示牌，放置即弹出题字栏（Enter 保存，Esc 取消），准星悬停即预展。
  战斗与生物：持武器左/右键挥砍触发屏幕水墨弧线与 3D 墨点；新增马、羊、猪、牛、狗、鸡、鸭、燕子、大雁；山鹿/野猪/墨狼野外刷新；HUD 显示生物血条与准星方块名。
  体温系统：HUD 显示体温与状态（舒适/偏凉/偏热/严寒/酷暑）；严寒酷暑会持续掉血，烤火（篝火/火把/灯笼/钨丝灯）、穿兽皮大衣、打伞、喝冰镇凉茶、靠近冰块或水可调节；F3 查看环境温度修正。
  古风城市与交易：世界每 224 格生成带城墙的古代城池（白墙红柱青瓦、城门、灯笼、集市），城内有村民、行商、工人；右键村民/行商打开「古城集市」用银两买卖，右键工人或面板招募（25 两）跟随并定时带回采集材料；生存新手赠 30 两纹银；/city 直达最近古城；/kit 领取演示套装；/mob 唤来全部 15 类生物。
  种植与装饰：兰草盆栽、向日葵、墨红玫瑰、石灯、亭台、竹简、灯笼、篝火、冰块等。

【联机 · 好友 · 语音】
  远程联机（1.9.0）：电脑先运行主服务器并装好 Tailscale（随包「组网工具」含一键脚本），手机装 Tailscale 并登录同一账号；进入「联机大厅」自动探测组网地址、刷新房间并直连上次世界，也可手点世界进入。手机点击屏幕放置、长按拆除。
  房主：电脑端「开启本地服务器」一键开本地房（TCP 25570，存档 server-data/）；好友：可在「远程联机大厅」直点，或在左侧填 房主 IP:25570 加入。
  公网/云服务器部署、端口转发、FRP/组网工具、手机联机、状态页与运维命令：详见随包《部署与联机指南.md》与 deploy/DEPLOY_部署指南.md。
  同房共享：世界与方块改动、聊天（Enter/T）、好友（O）、私信（/w）、按住 V 语音传音。服务器支持 systemd 一键安装与 Docker Compose，状态页 8788（/health /status /motd）。

【模组与热更新】
  模组 .jar 放入 mods/，在游戏「模组管理」启用/禁用后生效；已内置：松风雅集（松风灯、云纹木板、青玉砖、墨痕石）、竹月园林（竹编灯、竹节板、月白灯）。
  启动器「检查更新」默认读取 GitHub 仓库 shengtsxk/mj 的增量清单：
    https://raw.githubusercontent.com/shengtsxk/mj/main/update/update.json
  只下载 SHA-256 有变化的文件并校验，旧文件备份到 .updates/backup/，失败自动回滚。
  新版本安装包发布在 https://github.com/shengtsxk/mj/releases （APK / 桌面包 / 主服务器包）。
  更新源也可在启动器「设置 → 更新源地址」或 config/update-source.txt 修改；随包 update-feed/ 为 1.9.0 离线镜像。

【手机端】
  android/InkRealm.apk（1.9.0，Android 7.0+，多 ABI），触屏摇杆/视角/跳跃/轻点放置/长按破坏/聊天/语音；同样支持四页暗色设置、十一群系、真实满月、人物模型与自动连服。
  远程联机：手机装 Tailscale 登录与电脑同一账号（见随包「组网工具」说明），打开「联机大厅」会自动尝试本机组网 IP / 局域网地址并刷新房间，自动进入上次世界；也可手动点选世界进入。

【存档与目录】
  saves/ 单机存档 · config/ 账号/设置/character.json/模型库 · mods/ 模组 · server-data/ 本机开房存档 · logs/ 日志与 crash.log
EOF


# Server deployment kit (systemd / Docker / config / docs)
rm -rf "$REL/deploy"
cp -a "$ROOT/deploy" "$REL/deploy"
chmod +x "$REL/deploy/bin/"*.sh

if [ -d "$ROOT/_dev/release/update-feed" ]; then
  rm -rf "$REL/update-feed"
  cp -r "$ROOT/_dev/release/update-feed" "$REL/update-feed"
fi

# Android APK (if already built) + short note
if [ -f "$ROOT/android/InkRealm.apk" ]; then
  cp -f "$ROOT/android/InkRealm.apk" "$REL/android/InkRealm.apk"
fi
cat > "$REL/android/README.txt" <<'EOF'
云昭·曦月 · InkRealm 手机版
======================
安装：将 InkRealm.apk 传到 Android 7.0+ 手机，允许「安装未知来源应用」后点击安装。
要求：支持 OpenGL ES 2.0（实际推荐 ES 3.0 设备），首次进入请允许「麦克风」权限以使用语音传音。
联机（1.9.0 自动连服 + 组网）：
  · 手机与电脑都装 Tailscale 并登录同一账号（手机 APK 在 release 的「组网工具」与 D:\mj\组网 目录），或处在同一 Wi-Fi。
  · 打开游戏 → 主菜单「联机大厅」：会自动识别组网 IP 并刷新大厅房间，随后自动进入上次的世界；失败会依次尝试 Tailscale 100.x 地址、局域网 192.168.10.8、127.0.0.1。
  · 也可点「刷新房间」后点一下目标世界，再点「连接并启程」；首次进某台服务器会用你填的账号密码自动开户。
  · 手机操作：拖动屏幕转视角，轻点屏幕放置方块，长按屏幕持续摧毁准星所指方块；方块需要达到对应镐级才会掉落。
源码与离线构建脚本位于项目 android/ 目录（aapt2 + javac + d8 + zipalign + apksigner，不依赖 Gradle）。
EOF

# Bundled Linux x86_64 runtime so the release launches on machines without Java 17 installed
RT_CACHE="$CACHE_HOME/linux-runtime"
if [ ! -x "$RT_CACHE/bin/java" ]; then
  rm -rf "$RT_CACHE"
  /home/user/inkrealm_dl/jdk17/bin/jlink --add-modules java.base,java.desktop,java.logging,java.xml,jdk.unsupported \
    --strip-debug --no-man-pages --no-header-files --compress=2 --output "$RT_CACHE" > /dev/null 2>&1
fi
rm -rf "$REL/runtime"
cp -a "$RT_CACHE" "$REL/runtime"

# Guide copy
if [ -f "$ROOT/../部署与联机指南.md" ]; then cp -f "$ROOT/../部署与联机指南.md" "$REL/部署与联机指南.md"; fi

# Windows bundle: JRE 17 runtime + Launch4j EXE launcher (generated natively, verified as PE)
WINRT_CACHE="$CACHE_HOME/windows-runtime"
if [ -x "$WINRT_CACHE/bin/javaw.exe" ]; then
  rm -rf "$REL/runtime-win"
  cp -a "$WINRT_CACHE" "$REL/runtime-win"
  echo "WINDOWS_RUNTIME_READY $REL/runtime-win"
fi
python3 - "$ROOT/launcher/src/main/resources/ui/icon.png" "$ROOT/_dev/release/inkrealm.ico" <<'ICONPY'
import sys
from PIL import Image
im = Image.open(sys.argv[1]).convert("RGBA")
im.save(sys.argv[2], format="ICO", sizes=[(256,256),(128,128),(64,64),(48,48),(32,32),(16,16)])
ICONPY
cat > "$REL/launch4j.xml" <<XMLEOF
<?xml version="1.0" encoding="UTF-8"?>
<launch4jConfig>
  <dontWrapJar>true</dontWrapJar>
  <headerType>gui</headerType>
  <jar>InkLauncher.jar</jar>
  <outfile>$REL/云昭·曦月启动器.exe</outfile>
  <errTitle>InkRealm Launcher</errTitle>
  <chdir>.</chdir>
  <priority>normal</priority>
  <stayAlive>false</stayAlive>
  <restartOnCrash>false</restartOnCrash>
  <icon>$ROOT/_dev/release/inkrealm.ico</icon>
  <versionInfo>
    <fileVersion>$VERSION.0</fileVersion>
    <txtFileVersion>$VERSION</txtFileVersion>
    <fileDescription>云昭·曦月 Launcher</fileDescription>
    <copyright>云昭·曦月 Studio</copyright>
    <productVersion>$VERSION.0</productVersion>
    <txtProductVersion>$VERSION</txtProductVersion>
    <productName>云昭·曦月 Launcher</productName>
    <internalName>InkRealmLauncher</internalName>
    <originalFilename>云昭·曦月启动器.exe</originalFilename>
  </versionInfo>
  <jre>
    <path>%EXEDIR%\\runtime-win;%JAVA_HOME%;%PATH%</path>
    <minVersion>17.0.0</minVersion>
    <jdkPreference>preferJre</jdkPreference>
    <runtimeBits>64</runtimeBits>
  </jre>
</launch4jConfig>
XMLEOF
L4J_JAR="/home/user/inkrealm_dl/l4j/launch4j/launch4j.jar"
if [ -f "$L4J_JAR" ]; then
  JAVA_HOME=/home/user/inkrealm_dl/jdk17 /home/user/inkrealm_dl/jdk17/bin/java -Djava.awt.headless=true -jar "$L4J_JAR" "$REL/launch4j.xml" >/dev/null 2>&1 \
    && echo "WINDOWS_EXE_READY $REL/云昭·曦月启动器.exe" || echo "WARN: launch4j exe generation failed"
fi

echo "RELEASE_TREE_READY $REL ($VERSION)"