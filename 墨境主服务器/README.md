# 云昭·曦月 · 山河中枢（InkRealm Master Server）v1.9.0

《云昭·曦月 InkRealm》的**大型单机网游主服务器**：一个文件夹、一台电脑即可跑起完整的网游后端 —— 账号登录、在线大厅、好友与聊天、世界房间调度（每个世界一个独立 `InkServer` 分片进程）、公告与版本更新下发、资源仓库、人物模型工坊、云存档、排行榜、以及自带的水墨风 Web 管理后台。

> 不用装数据库、不用装 Java、不用 Docker：文件夹里自带 Linux / Windows 两套 Java 17 运行时（`runtime/`、`runtime-win/`），解压即开服。

---

## 一、30 秒开服

| 系统 | 启动方式 |
| --- | --- |
| **Windows** | 双击根目录 **`启动主服务器.bat`**（会弹出一个控制台窗口，关掉即停服） |
| **Linux** | 终端执行 `bash 启动主服务器.sh`（前台）或 `bash bin/start-daemon.sh`（后台，日志进 `logs/`） |

启动成功后会看到：

```
云昭·曦月 · 山河中枢   v1.9.0
管理后台: http://127.0.0.1:8790/admin
状态接口: http://127.0.0.1:8790/api/status
```

首次启动会自动种下两个世界并拉起房间进程：

| 房间 | 世界名 | 地貌 / 模式 | 联机地址（本机） |
| --- | --- | --- | --- |
| r-1001 | 云昭·曦月 · 山河一区 | 青绿山水 / 创造 | `127.0.0.1:25601` |
| r-1002 | 云昭·曦月 · 沧浪之滨 | 沧浪大洋 / 生存 | `127.0.0.1:25602` |

- **管理后台**：浏览器打开 `http://127.0.0.1:8790/admin`，默认管理员 **`admin` / `inkrealm-admin`**（上线前请到 `conf/master.properties` 改掉 `admin-password`）。
- **客户端进服**：打开《云昭·曦月》→ 主菜单「**联机大厅**」→ 服务器地址填 `127.0.0.1:25601`（或 25602），输入通行证账号密码（首次自动开户）即可进入。
- **停止**：Linux `bash bin/stop.sh`；Windows 在控制台窗口按 `Ctrl+C` 或关窗。
- **查看状态**：Linux `bash bin/status.sh`；Windows 浏览器看后台或访问 `/api/status`。

> 让朋友连进来、局域网/公网部署、端口转发、内网穿透、systemd 守护等，见 **[docs/部署与联机指南.md](docs/部署与联机指南.md)**。

---

## 二、功能总览

**账号与社交**
- 注册 / 登录 / 登出 / 令牌续期（PBKDF2-HMAC-SHA256 90000 轮加盐，密码不落盘；会话默认 168 小时）
- 昵称 2–16 位中文/字母/数字/下划线/短横线；登录失败限流；管理员可封禁（附原因）与解封、调整角色
- 在线状态上报 / 在线列表、好友添加与删除、全局聊天大厅（保留最近 600 条）

**世界房间（核心）**
- 每个世界是一个独立 `InkServer.jar` 子进程：独立端口、独立存档目录 `data/rooms/<id>/world/`、独立日志
- 端口池：游戏端口 `25601–25608`，对应房间状态端口 `8801–8808`，最多 8 个世界同开
- 房间操作：创建 / 启动 / 停止 / 重启 / 销毁 / 改配置（名称、卷首语、模式、自动启动）/ 查日志 / 加入（返回联机地址并累计加入次数）
- 权限：登录用户可创建（每人最多 3 个），房主或管理员可启停/销毁；`public-host=auto` 时按访问者的 Host 返回对应联机地址（本机访问是 `127.0.0.1:25601`，用公网 IP 访问后台就是 `公网IP:25601`）
- 2 秒轮询房间状态，自动更新在线人数、运行状态

**内容与生态**
- 公告（可置顶）、版本更新 feed（`latest?platform=android|desktop`，保留 20 条历史）
- 资源仓库：任意文件上传（默认单文件 ≤ 32MB）、下载、删除（上传者或管理员）
- **人物模型工坊**：上传自定义体素人物模型 JSON（格式与启动器「人物建模」完全一致，校验 `kind/pivot/offset/size/color`，1–40 个部件），可直接下载导入启动器
- 云存档：上传 gzip 压缩存档（原始 ≤ 16MB）、列表、下载、删除
- 排行榜：`score = playtime + kills×10 + blocks×2 - deaths×2`，各项取历史最大值防刷低

**管理后台（Web，单文件水墨 UI）**
- 总览（在线人数、世界数、账号数、运行时长、CPU/内存/磁盘/JVM 负载、实时曲线、联机地址一键复制、审计动态）
- 世界房间（表单开新世界、启停/重启/看日志/销毁、复制联机地址）
- 玩家账号（搜索、封禁/解封、设为管理员）
- 公告与更新（发布/删除公告、下发新版本 feed）
- 资源仓库 / 人物模型工坊 / 云存档 / 排行榜 / 聊天大厅 / 审计与日志
- 后台截图见 [`docs/screenshots/`](docs/screenshots/)

**运维**
- 纯 JDK `com.sun.net.httpserver` + 文件存储（JSON + 二进制），无数据库依赖
- Linux/Windows 双运行时；可 systemd 守护；`bin/start-daemon.sh` / `bin/stop.sh` / `bin/status.sh`
- 接口文档见 **[docs/API接口文档.md](docs/API接口文档.md)**（全部 REST 端点 + curl 示例）

---

## 三、目录结构

```
云昭·曦月主服务器/
├── 启动主服务器.bat            Windows 双击启动（用自带 runtime-win）
├── 启动主服务器.sh             Linux 前台启动
├── InkMaster.jar               主服务器程序（可执行 jar，源码在 src/）
├── InkServer.jar               世界房间服务端（每个世界一个子进程）
├── lib/                        房间服务端依赖（gdx）
├── runtime/                    Linux Java 17 运行时（jlink，≈36MB）
├── runtime-win/                Windows Java 17 运行时（≈128MB）
├── conf/master.properties      全部配置项（端口、管理员密码、端口池等）
├── bin/
│   ├── start.sh                前台启动
│   ├── start-daemon.sh         后台启动（写 logs/master.pid、logs/console.log）
│   ├── stop.sh                 停止主服务器与所有房间
│   └── status.sh               查看运行状态与 /api/status
├── web/index.html              Web 管理后台（单文件，无需构建）
├── data/                       运行数据（账号、会话、房间、模型、资源、存档、排行、聊天、审计）
│   └── rooms/<id>/world/       各世界的存档目录
├── logs/                       主服务器日志、房间日志、审计控制台输出
├── docs/
│   ├── 部署与联机指南.md       本机 / 局域网 / 公网 / 内网穿透 全流程
│   ├── API接口文档.md          全部 REST API 与 curl 示例
│   └── screenshots/            管理后台截图
└── src/
    ├── build.sh                重新编译 InkMaster.jar
    └── inkrealm/master/MasterServer.java
```

---

## 四、配置速查（`conf/master.properties`）

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `bind` | `0.0.0.0` | 主服务器 HTTP 监听地址（`0.0.0.0` 允许局域网/公网访问，只想本机用可改 `127.0.0.1`） |
| `http-port` | `8790` | 管理后台 + API 端口 |
| `public-host` | `auto` | 写进联机地址的主机名：`auto` 自动跟随访问地址；也可写死 `公网IP` 或 `game.example.com` |
| `server-name` | `云昭·曦月 · 山河中枢` | 服务器显示名 |
| `motd` | `松风入画，墨起山河。…` | 大厅卷首语 |
| `admin-user` / `admin-password` | `admin` / `inkrealm-admin` | Web 管理后台账号密码（**上线前必改**） |
| `admin-token` | 空 | 可选的固定管理密钥（请求头 `X-Admin-Token`），留空不启用 |
| `room-port-start` | `25601` | 世界房间游戏端口起点（依次 25601–25608） |
| `room-http-port-start` | `8801` | 房间状态端口起点（依次 8801–8808） |
| `room-max` | `8` | 最多同时存在/运行的世界数 |
| `room-java-opts` | `-Xmx512m` | 每个房间 JVM 内存参数 |
| `room-autostart` | `true` | 主服务器启动时是否自动拉起之前配置为自动启动的世界 |
| `asset-limit-mb` | `32` | 资源仓库单文件上限（MB） |
| `session-ttl-hours` | `168` | 登录令牌有效期（小时） |

修改后重启主服务器生效（Linux：`bash bin/stop.sh && bash bin/start-daemon.sh`；Windows：关窗后双击 bat）。

---

## 五、端口一览

| 端口 | 用途 | 是否需要对公网开放 |
| --- | --- | --- |
| `8790/TCP` | 主服务器 API + Web 管理后台 | 需要（后台与大厅；至少你自己要能访问） |
| `25601–25608/TCP` | 各世界房间游戏端口（客户端「联机大厅」连接） | **需要**（按实际运行的世界开放） |
| `8801–8808/TCP` | 各房间本地状态/日志接口（主服务器轮询用） | **不需要**（仅本机 127.0.0.1 使用，请勿暴露公网） |

---

## 六、常见问题

- **启动提示端口被占用**：先 `bash bin/status.sh` 看是否已在运行；或改 `conf/master.properties` 的 `http-port` / 端口池起点。
- **忘记管理员密码**：编辑 `conf/master.properties` 的 `admin-password` 后重启；已登录后也在后台可改。
- **世界房间没起来**：看 `logs/room-r-1001.log` 与 `logs/master.log`，常见是端口被其他进程占用。
- **朋友连不上**：按「部署与联机指南」检查三件事——① 云服务器安全组/本机防火墙放行 `8790` 和 `25601–25608`；② `public-host` 是否正确（或改成公网 IP）；③ 家里宽带无公网 IP 时用 Tailscale/ZeroTier/frp。
- **数据备份**：整目录复制 `data/` 即可（账号、房间、模型、存档都在里面）。
- **重新编译主服务器**：Linux 下执行 `bash src/build.sh`（需要 JDK 17；默认找 `/home/user/inkrealm_dl/jdk17`，也认 `JAVA_HOME`/`java`）。

---

## 七、相关文档

- [docs/部署与联机指南.md](docs/部署与联机指南.md) —— 怎么部署、怎么让其他人连、防火墙与端口转发、内网穿透、systemd、排错
- [docs/API接口文档.md](docs/API接口文档.md) —— 全部 REST 接口、鉴权方式与 curl 示例
- 客户端与联机服务器部署：发行包内 `部署与联机指南.md`