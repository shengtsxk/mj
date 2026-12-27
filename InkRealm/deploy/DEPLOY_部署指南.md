# 云昭·曦月 · InkRealm 联机服务器部署指南

> 适用版本：InkServer 1.6.0 ｜ 支持 Linux（systemd）、Windows、Docker、云服务器公网部署。
> 一台 1 核 1G 的云服务器即可流畅承载数十位旅人同游。服务端只依赖 Java 17+ 与一个 `lib/gdx-1.14.2.jar`。

## 一、目录结构

```
InkServer.jar                联机服务端主程序（TCP 25570 + HTTP 8788）
lib/gdx-1.14.2.jar           服务端唯一依赖
runtime/                     Linux x86_64 精简 Java 17 运行时（完整发行包自带，可省略）
server-data/                 存档：world.json（种子/时间）、edits.txt（方块改动）、users.json（账号/好友/私信）
deploy/conf/server.properties  服务器配置（端口、房间名、种子、地貌、模式）
deploy/bin/start.sh          前台启动（Linux / 调试）
deploy/bin/start.bat         Windows 一键启动
deploy/bin/install-systemd.sh  Linux 一键安装为 systemd 开机自启服务
deploy/bin/uninstall-systemd.sh 卸载服务（不动存档）
deploy/bin/backup.sh         打包备份 server-data 到 backups/
deploy/Dockerfile、docker-compose.yml  容器化部署
deploy/nginx.conf.example    域名反向代理示例
```

> 如果你下载的是独立的《云昭·曦月服务端》压缩包，解压后目录结构完全相同，直接执行下述命令即可。

## 二、Linux 一键部署（推荐，systemd）

```bash
# 1. 解压（示例目录 /opt/InkRealm）
# 上传发行包到服务器后（例：/root/云昭·曦月InkRealm-1.6.0.zip），解压得到 /opt/InkRealm
sudo mkdir -p /opt && cd /opt && sudo unzip -q ~/云昭·曦月InkRealm-1.6.0.zip
cd /opt/InkRealm

# 2. 一键安装为开机自启服务（自动探测自带 runtime 或系统 Java 17）
sudo bash deploy/bin/install-systemd.sh

# 3. 检查运行状态与日志
systemctl status inkrealm-server
journalctl -u inkrealm-server -f
curl http://127.0.0.1:8788/health
```

安装脚本会生成 `/etc/systemd/system/inkrealm-server.service`，进程异常退出 3 秒后自动拉起，日志写入系统 journal。
**云服务器务必在控制台「安全组 / 防火墙」放行入站 TCP 25570（游戏）与 8788（状态页，可仅对管理 IP 开放）。**

修改配置后重启生效：

```bash
sudo nano /opt/InkRealm/deploy/conf/server.properties
sudo systemctl restart inkrealm-server
```

常用运维命令：

```bash
systemctl stop inkrealm-server         # 停止（自动保存存档）
systemctl restart inkrealm-server      # 重启
sudo bash deploy/bin/backup.sh         # 立即备份存档到 backups/
crontab -e                             # 例：每天 04:00 自动备份
# 0 4 * * * /opt/InkRealm/deploy/bin/backup.sh
sudo bash deploy/bin/uninstall-systemd.sh   # 卸载服务（保留存档）
```

## 三、手动 / 前台启动（排查问题）

```bash
cd /opt/InkRealm
bash deploy/bin/start.sh
# 或指定内存与临时参数（命令行参数优先于配置文件）
INKREALM_SERVER_MEM=2G bash deploy/bin/start.sh --port 25570 --name "云昭·曦月 · 云上房间"
```

看到 `云昭·曦月 · InkRealm 联机服务器 v1.6.0`、`监听端口 : 25570`、`状态接口 : http://0.0.0.0:8788/health` 即启动成功。按 `Ctrl+C` 安全保存并退出。

## 四、Windows 部署

1. 安装 Java 17（如 Eclipse Temurin / Oracle JDK 17）。
2. 解压发行包，双击 `云昭·曦月启动器.bat` 可临时开本地房间；长期开服请双击 `deploy\bin\start.bat`。
3. 放行 Windows 防火墙入站 TCP 25570：`netsh advfirewall firewall add rule name="InkRealm" dir=in action=allow protocol=TCP localport=25570,8788`。
4. 如需开机自启，可用「任务计划程序」在开机时运行 `deploy\bin\start.bat`。

## 五、Docker / Docker Compose 部署

```bash
# 在发行包根目录执行
docker compose -f deploy/docker-compose.yml up -d --build
docker compose -f deploy/docker-compose.yml logs -f
curl http://127.0.0.1:8788/health
# 停止
docker compose -f deploy/docker-compose.yml down
```

也可单独构建：`docker build -f deploy/Dockerfile -t inkrealm-server:1.6.0 .`
容器把 `server-data/` 挂载到宿主机 `../server-data`（即发行包根目录下），`conf/server.properties` 只读挂载，改配置后 `docker compose restart` 生效。

## 六、配置项 `deploy/conf/server.properties`

| 配置项 | 默认值 | 说明 |
|---|---|---|
| `port` | `25570` | 联机游戏端口（TCP） |
| `http-port` | `8788` | 状态页/健康检查端口，`0` 关闭 |
| `data` | `server-data` | 存档目录，相对路径以服务器根目录为基准 |
| `name` | `云昭·曦月 · 山水方界` | 房间名，显示在客户端联机进房提示与状态页 |
| `motd` | `松风入画，墨起山河…` | 迎宾卷首语，显示在状态页与 `/motd` |
| `seed` | `20261222` | 世界种子；首次生成后以 `world.json` 为准 |
| `world-type` | `shanshui` | `shanshui` 青绿山水 / `bamboo` 墨竹幽林 / `snow` 寒江雪岭 / `islands` 云梦群岛 |
| `mode` | `creative` | `creative` 创造 / `survival` 生存 |
| `time` | `0.34` | 初始时辰 0.0–1.0（0.25 日出、0.5 正午、0.75 日落） |

## 七、状态接口与监控

| 接口 | 返回 |
|---|---|
| `GET /` | 水墨风格状态网页（浏览器直接打开即可查看） |
| `GET /health` | `{"status":"ok","ok":true,"name":"…","version":"1.6.0","online":0,"uptimeSeconds":…}` |
| `GET /status` | 同上并附带 `players` 在线名单、`players` 数量、`edits` 方块改动数、`motd` |
| `GET /motd` | 纯文本卷首语 |

```bash
curl -s http://服务器IP:8788/health
# 可用作云负载均衡 / 宝塔 / Uptime Kuma 的健康检查地址
```

## 八、域名与反向代理

参考 `deploy/nginx.conf.example`：HTTP 80/443 反代到 `127.0.0.1:8788` 即可用域名访问状态页；
联机端口 25570 为原生 TCP 协议，直接放行即可（或在支持 `stream` 模块的 Nginx 上做 TCP 透传）。

## 九、客户端如何联机

1. 电脑端 / 手机端打开游戏 → 主菜单「联机大厅」。
2. 服务器地址填 `服务器公网IP:25570`（同局域网可填内网 IP；本机测试 `127.0.0.1:25570`）。
3. 输入通行证账号与密码：首次进入某台服务器会自动开户，再次进入校验同一密码。
4. 进入后共享世界与方块改动、Enter/T 聊天、O 社交面板加好友与私信、按住 V 语音传音。
5. 启动器「联机大厅 → 启动本地房间」等价于 `deploy/bin/start.sh`，仅用于房主临时开黑；公网长期开服请用本指南的 systemd / Docker 方案。

## 十、升级、备份与恢复

- **升级服务端**：停止服务 → 备份 `server-data/` → 覆盖 `InkServer.jar` 与 `lib/`（保留 `server-data/`、`deploy/conf/`）→ 启动。客户端启动器的热更新也会在下次重启时替换 `InkServer.jar`。
- **备份**：`bash deploy/bin/backup.sh`，或直接打包 `server-data/`；`world.json`、`edits.txt`、`users.json` 均为纯文本，可随时查看。
- **恢复**：停止服务 → 用备份文件覆盖 `server-data/` 内容 → 启动。
- **日志**：systemd 用 `journalctl -u inkrealm-server -f`；前台启动直接看终端输出；启动器本地房间日志在 `logs/server.log`。
- **常见问题**：
  - 连不上：检查云安全组/本机防火墙 TCP 25570 是否放行、`systemctl status inkrealm-server` 是否 running。
  - 8788 打不开但 25570 正常：可能该端口被占用，服务端日志会打印「HTTP 状态端口启动失败（不影响联机）」，修改 `http-port` 或设为 0 即可。
  - 提示「账号已存在，密码不正确」：该服务器上此账号已被其他密码注册过，换账号名或使用原密码。
