# 墨境 · InkRealm（mj）

水墨界面 × 写实体素沙盒的大型单机网游：电脑端 / 安卓端客户端 + 大型单机主服务器（账号、联机大厅、世界房间、Web 管理后台）。

当前版本：**1.9.1「山河中枢 · 自动更新 / 账号管理 / 好友面板」**（2026-12-25，构建号 192）

## 下载（GitHub Releases）

每次发布都会把三个安装包挂在同一个 Release 下，资产名固定，`latest` 直链永远指向最新版：

| 文件 | 说明 | 稳定直链 |
| --- | --- | --- |
| `InkRealm.apk` | 安卓 7.0+ 客户端 | <https://github.com/shengtsxk/mj/releases/latest/download/InkRealm.apk> |
| `InkRealm-Desktop.zip` | 电脑桌面端（Windows 启动器 .exe + 自带 JRE + 安卓 APK + 组网工具） | <https://github.com/shengtsxk/mj/releases/latest/download/InkRealm-Desktop.zip> |
| `InkRealm-Server.zip` | 大型单机主服务器（InkMaster / InkServer / Web 后台 / 双系统运行时 / 组网工具） | <https://github.com/shengtsxk/mj/releases/latest/download/InkRealm-Server.zip> |

版本页：<https://github.com/shengtsxk/mj/releases>

## 更新检查路径（统一指向本仓库）

- **桌面启动器「检查更新」** 默认更新清单：
  `https://raw.githubusercontent.com/shengtsxk/mj/main/update/update.json`
  - 清单里每个文件带 `sha256`，`url` 是相对 `update/update.json` 的路径（`files/...`），客户端只下载哈希有变化的文件，校验后替换，失败自动回滚。
  - 启动器「设置 → 更新源地址」或发行目录 `config/update-source.txt` 可改成同名镜像；旧版 `http://127.0.0.1:8787/update.json` 会被自动迁移到上面的 GitHub 地址。
- **主服务器更新下发**：`/api/update?platform=desktop|android` 与 `/api/feed/latest` 中的 `downloadUrl` / `apkUrl` 均指向本仓库 Releases 的 `latest/download` 稳定直链（源码默认值与 `墨境主服务器/data/feed.json` 已同步）。
- 完整安装包（APK / 桌面包 / 服务器包）超过 100 MB 不能进 Git 对象，统一上传到 **GitHub Releases** 资产。

## 目录结构

```
InkRealm/                 客户端与联机核心源码（Java 17 + libGDX，Maven 多模块）
  core/                   游戏核心：体素引擎、世界生成、渲染、玩法、界面
  desktop/                桌面启动入口
  launcher/               水墨桌面启动器（登录、更新检查 HotUpdater、开房、人物建模）
  android/                安卓壳工程（aapt2 + javac + d8 + apksigner 离线构建）
  server/                 房间服务端 InkServer
  sdk/                    共享 SDK
  assets/ assets-source/  字体、音频、界面与贴图源文件
  deploy/                 systemd / Docker 部署套件
  mods/                   内置数据模组
  _dev/scripts/           构建与发布脚本（build-dev / build-release / build-apk / make_update_manifest）
  _dev/keystore/          APK 签名密钥（inkrealm.jks，供后续版本覆盖安装）
  _dev/tests/             联机与热更新探针
墨境主服务器/             大型单机主服务器源码（InkMaster.java、web 后台、docs、组网工具）
update/                   GitHub 热更新清单：update.json + files/**（客户端检查更新读取这里）
scripts/                  发布脚本（publish-release.sh 等）
部署与联机指南.md         局域网 / 组网 / 远程联机三件套说明
```

## 从源码构建

在本机（云主机）已装好工具链，脚本默认使用以下路径：

- JDK 17：`/home/user/inkrealm_dl/jdk17`
- Maven 离线仓库：`/home/user/.m2`（`/home/user/inkrealm_dl/maven/bin/mvn -o`）
- 安卓 SDK：`/home/user/android_sdk`
- Launch4j：`/home/user/inkrealm_dl/l4j/launch4j/launch4j.jar`
- 运行时缓存：`InkRealm/_dev/release/linux-runtime`、`windows-runtime`（仓库不含 180MB 运行时缓存；可通过 `INKREALM_CACHE=/path/to/InkRealm/_dev/release` 复用主工程缓存）

```bash
# 1) 编译全部 Java 模块（core / launcher / desktop / server / sdk）
bash InkRealm/_dev/scripts/build-dev.sh

# 2) 组装桌面发行树（含 Windows .exe 启动器）
INKREALM_CACHE=/home/user/Doubao/chats/38461511629431042/InkRealm/_dev/release \
  bash InkRealm/_dev/scripts/build-release.sh

# 3) 构建安卓 APK（可选）
bash InkRealm/_dev/scripts/build-apk.sh
cp -f InkRealm/android/InkRealm.apk InkRealm/_dev/release/InkRealm/android/InkRealm.apk

# 4) 重新编译主服务器
bash 墨境主服务器/src/build.sh
```

## 发布新版本（以后更新都走这里）

一键发布（构建 → 刷新更新清单 → 提交推送 → 上传 GitHub Release 资产）：

```bash
export GITHUB_TOKEN=<你的 GitHub Token>   # 需要 repo 权限；只在本机环境变量里使用
bash scripts/publish-release.sh 1.9.1
```

脚本会依次执行：

1. `build-dev.sh`、`build-release.sh`、`build-apk.sh`、`墨境主服务器/src/build.sh`；
2. 用 `InkRealm/_dev/scripts/make_update_manifest.py` 按当前发行树重新生成 `update/update.json` 与 `update/files/**`（全新 SHA-256）；
3. 生成 `dist/InkRealm.apk`、`dist/InkRealm-Desktop.zip`、`dist/InkRealm-Server.zip`（`dist/` 不入库，只上传 Releases）；
4. `git add -A && git commit && git push` 到 `main`；
5. 创建/更新 tag `v<版本>` 的 Release，上传三个固定名资产：`InkRealm.apk`、`InkRealm-Desktop.zip`、`InkRealm-Server.zip`。

不构建、只同步源码并推送：

```bash
git add -A && git commit -m "feat: ..." && git push
```

### 版本更新注意事项

- `update/update.json` 必须与桌面发行树中 `InkRealm.jar`、`InkLauncher.jar`、`InkServer.jar`、`lib/inkrealm-core-<版本>.jar`、`mods/*.jar`、`content/{tips.txt,motd.txt,news.json}` 的 SHA-256 一致，否则客户端会重复下载；发布脚本已自动处理并校验。
- 每次新版本必须使用同一个签名密钥 `InkRealm/_dev/keystore/inkrealm.jks`，否则 Android 无法覆盖安装旧版本。
- 三个 Release 资产文件名保持固定（`InkRealm.apk` / `InkRealm-Desktop.zip` / `InkRealm-Server.zip`），这样 `releases/latest/download/<文件名>` 与主服务器的更新链接永远有效；版本号体现在 tag / 发布标题里。
- 单文件不要超过 100 MB 提交进 Git；大文件走 Releases。

## 1.9.1 主要内容

- **每次启动自动检查更新**：桌面启动器启动后自动读取 `update/update.json`，发现新版自动增量下载、SHA-256 校验并热更新；`InkLauncher.jar` 自身采用 pending 延迟替换，自动重启助手完成无缝升级。Android 与直接启动的桌面版在游戏主菜单自动检查版本/构建号并弹出更新提示与下载入口。
- **账号管理**：桌面启动器右上角「账号管理」可查看本机全部账号、使用账号、修改密码、注销账号、退出当前账号；游戏内主菜单「账号」进入账号管理界面，可查看当前账号/本机账号、修改密码、退出或切换账号。
- **好友面板**：桌面启动器右上角「好友面板」自动用同一账号密码同步山河中枢，显示好友在线/离线与所在位置、在线旅人，支持按名字加好友、删除好友，12 秒自动刷新，并以 20 秒心跳维持在线状态；游戏内社交面板升级为「好友面板」（O 键 / 手机右上角「友」），含好友请求、房间旅人、私信与公告。
- 继续保留：山河中枢每 3 秒实时统计在线人数与去重注册账号数；全链路防英文大小写/全半角重名。
- Android `versionCode=192` / `versionName=1.9.1`；更新清单新增 `build=192` 以区分同版本号构建。

## 1.9.0 主要内容

- 世界：区块高度上限 128 格、地底约 300 格基岩；七种世界类型 + 十一种群系按概率交错随机生成（新增云上高原 / 苍茫山脉 / 阡陌平原 / 栖霞盆地）；新增桃树 / 柳树 / 樱花树；去雾、真实满月、光追强度上限 200%。
- 玩法：方块工具等级掉落（木镐→石镐→墨铁镐→钻石镐）；手机点击放置 / 长按破坏 / 平滑转视角；夜晚与地底新增墨傀 / 白骨妖 / 山魈 / 赤魇；新增床、煤炭、木斧配方。
- 联机：联机大厅自动探测 Tailscale 组网 IP、自动刷新房间与自动连服上次世界；随包组网工具说明。
- 服务端：主服务器 1.9.0，管理后台 11 种世界类型；更新源指向本仓库 Releases。

旧版回顾：1.8.0 远程联机大厅；1.7.0 农耕灌溉 / 冶炼 / 电动马达 / 古城村民繁衍 / 马鞍骑乘；1.6.0 电力电路与八大矿脉；1.5.0 写实天空与大型主服务器。