# 云昭·曦月主服务器 · API 接口文档（v1.5.0）

- 基地址：`http://<主机>:8790`（本机 `http://127.0.0.1:8790`）
- 所有接口返回 JSON（下载接口返回文件字节），统一带 `"ok": true|false`；失败时 `error` 为中文原因。
- 请求体均为 UTF-8 JSON（资源上传、云存档上传、模型上传为原始字节流）。
- 支持跨域（CORS），允许请求头：`Content-Type, Authorization, X-Admin-Token, X-Auth-Token`。

## 鉴权方式

| 方式 | 用法 | 适用 |
| --- | --- | --- |
| 玩家令牌 | 登录/注册返回 `token`，后续请求带 `Authorization: Bearer <token>`（也可用 `X-Auth-Token: <token>`） | 需要登录的玩家接口 |
| 管理令牌 | `POST /api/admin/login` 返回 `token`（12 小时有效），带 `Authorization: Bearer <token>` | 所有 `/api/admin/*` 接口 |
| 固定管理密钥 | 配置文件 `admin-token=xxx` 非空时，请求头带 `X-Admin-Token: xxx` | 同上（无需先登录） |

> 下文的 `$TOKEN` 指玩家令牌，`$ADMIN` 指管理令牌。示例里用 Linux/macOS 的 `curl`；Windows 请用 Git Bash / WSL 或把单引号换成双引号并转义。

---

## 1. 状态与发现（无需登录）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/health` | 健康检查 |
| GET | `/api/ping` | 简易探活：`{"ok":true,"name":"…","version":"1.5.0"}` |
| GET | `/api/status` | 运行概览：在线人数、账号数、房间总数/运行数、资源/模型/存档数、最新版本、地貌列表、端口等 |
| GET | `/api/server` | 服务器信息：`lanAddresses`（本机局域网 IP）、`publicHost`、端口池、各世界 `address` 与状态 |
| GET | `/admin`、`/` | Web 管理后台页面（`web/index.html`） |

```bash
curl http://127.0.0.1:8790/api/status
curl http://127.0.0.1:8790/api/server
```

---

## 2. 账号认证 `/api/auth/*`

| 方法 | 路径 | 鉴权 | 请求体 / 参数 | 说明 |
| --- | --- | --- | --- | --- |
| POST | `/api/auth/register` | 否 | `{"name":"墨客","password":"1234"}` | 注册并直接返回 `user`、`token`、`expires`。昵称 2–16 位中文/字母/数字/下划线/短横线；密码 4–64 位 |
| POST | `/api/auth/login` | 否 | `{"name":"墨客","password":"1234"}` | 登录；封禁账号返回 403 并带原因；同账号连续失败 8 次返回 429 |
| POST | `/api/auth/logout` | 玩家 | 无 | 注销当前令牌 |
| GET | `/api/auth/me` | 玩家 | 无 | 当前账号信息（`user`、`admin`、`expires`） |

```bash
curl -X POST http://127.0.0.1:8790/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"name":"测试旅人","password":"pass1234"}'

curl http://127.0.0.1:8790/api/auth/me -H "Authorization: Bearer $TOKEN"
```

---

## 3. 在线、好友与聊天

| 方法 | 路径 | 鉴权 | 请求体 / 参数 | 说明 |
| --- | --- | --- | --- | --- |
| POST | `/api/presence` | 玩家 | `{"status":"在大厅","room":"r-1001","client":"desktop"}` | 上报心跳/在线状态（90 秒内视为在线） |
| GET | `/api/online` | 否 | 无 | 当前在线玩家列表 `{"ok":true,"count":N,"players":[{name,status,room}]}` |
| GET | `/api/friends` | 玩家 | 无 | 好友列表（含在线状态与所在房间） |
| POST | `/api/friends/add` | 玩家 | `{"name":"对方昵称"}` | 添加好友（双向） |
| POST | `/api/friends/remove` | 玩家 | `{"name":"对方昵称"}` | 删除好友 |
| GET | `/api/chat` | 否 | `?limit=60&since=0` | 聊天记录（按 id 倒序取最近 N 条，最大 200；`since` 取更大 id） |
| POST | `/api/chat` | 玩家 | `{"text":"你好","room":"r-1001"}` | 发言（1–300 字），保留最近 600 条 |

```bash
curl -X POST http://127.0.0.1:8790/api/chat -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"text":"山河有相逢，欢迎入画。","room":"r-1001"}'
curl 'http://127.0.0.1:8790/api/chat?limit=20'
```

---

## 4. 世界房间 `/api/rooms`

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/rooms` | 否 | 世界列表；`?all=1` 返回完整字段；返回 `host` 与每个房间的 `address`（联机地址） |
| POST | `/api/rooms` | 玩家 | 创建世界并（默认）启动。请求体：`name`、`worldType`、`mode`(`creative`/`survival`)、`motd`、`seed`、`autoStart`(默认 true)、`start`(默认 true)。每人最多 3 个，全服上限 `room-max` |
| GET | `/api/rooms/{id}` | 否 | 单个世界详情 |
| DELETE | `/api/rooms/{id}` | 房主/管理员 | 停止并销毁世界，同时删除 `data/rooms/{id}` 存档目录 |
| POST（或 GET） | `/api/rooms/{id}/join` | 否 | 加入：若已停且 `autoStart` 则自动拉起，返回 `host/port/address/status/room`。请求体可选 `{"user":"玩家名"}` |
| POST | `/api/rooms/{id}/start` | 房主/管理员 | 启动世界 |
| POST | `/api/rooms/{id}/stop` | 房主/管理员 | 停止世界 |
| POST | `/api/rooms/{id}/restart` | 房主/管理员 | 重启世界 |
| POST | `/api/rooms/{id}/config` | 房主/管理员 | 修改：`name`、`motd`、`mode`、`autoStart`（传哪个改哪个） |
| GET | `/api/rooms/{id}/logs` | 否 | 该房间最近 150 行日志 `{"ok":true,"id":"r-1001","log":"…"}` |

**地貌 `worldType` 取值**：`shanshui` 青绿山水、`bamboo` 墨竹幽林、`snow` 寒江雪岭、`islands` 云梦群岛、`ocean` 沧浪大洋、`desert` 大漠孤烟、`jiangnan` 江南水乡。

**房间对象字段**：`id`、`name`、`worldType`、`worldName`、`mode`、`motd`、`owner`、`port`、`httpPort`、`maxPlayers`、`seed`、`createdAt`、`joins`、`autoStart`、`status`（`running`/`stopped`/`starting`/`error`）、`online`、`players`、`address`、`host`。

```bash
# 创建并启动一个江南水乡生存世界
curl -X POST http://127.0.0.1:8790/api/rooms -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"云昭·曦月 · 江南烟雨","worldType":"jiangnan","mode":"survival","motd":"小桥流水，烟雨江南。","autoStart":true}'

# 获取某个世界的联机地址（返回形如 "127.0.0.1:25603"）
curl -X POST http://127.0.0.1:8790/api/rooms/r-1003/join -H "Authorization: Bearer $TOKEN"

# 重启、看日志、销毁
curl -X POST http://127.0.0.1:8790/api/rooms/r-1003/restart -H "Authorization: Bearer $ADMIN"
curl http://127.0.0.1:8790/api/rooms/r-1003/logs
curl -X DELETE http://127.0.0.1:8790/api/rooms/r-1003 -H "Authorization: Bearer $ADMIN"
```

---

## 5. 公告与更新

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/announcements` | 否 | 公告列表（置顶优先，其次按时间倒序） |
| GET | `/api/update/latest` | 否 | 最新版本信息；`?platform=android` 时 `url` 取 `apkUrl`，否则取 `downloadUrl` |

```bash
curl 'http://127.0.0.1:8790/api/update/latest?platform=android'
```

返回字段：`version`、`notes`、`url`、`downloadUrl`、`apkUrl`、`sha256`、`size`、`publishedAt`。

---

## 6. 资源仓库 `/api/resources`

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/resources` | 否 | 资源列表（`id/name/desc/size/sha256/uploader/ts/downloads/downloadUrl`） |
| POST | `/api/resources/upload?name=文件名&desc=说明` | 玩家 | **请求体为文件原始字节**（`Content-Type: application/octet-stream` 或任意），上限 `asset-limit-mb`（默认 32MB） |
| GET | `/api/resources/{id}/download` | 否 | 下载文件原始字节（下载数 +1） |
| DELETE | `/api/resources/{id}` | 上传者/管理员 | 删除资源 |

```bash
# 上传（注意 URL 中中文参数做 URL 编码更稳妥）
curl -X POST 'http://127.0.0.1:8790/api/resources/upload?name=map-pack.zip&desc=%E7%A4%BA%E4%BE%8B' \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/octet-stream' \
  --data-binary @map-pack.zip

# 下载
curl -OJ http://127.0.0.1:8790/api/resources/res-1001/download
```

---

## 7. 人物模型工坊 `/api/models`

模型 JSON 与《云昭·曦月》启动器「人物建模」的 `config/character.json` 完全一致，可通过启动器「导入自定义模型(.json)」直接使用。

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/models` | 否 | 模型列表（`id/name/author/uploader/desc/parts/size/ts/downloads/downloadUrl`） |
| POST | `/api/models?author=作者名&desc=简介` | 玩家 | **请求体为模型 JSON 原文**（≤ 512KB）。校验：`name` 1–32 字；`parts` 数组 1–40 项；每项含 `name`、`kind`∈`{leg_l,leg_r,arm_l,arm_r,body,head}`、`pivot[3]`、`offset[3]`、`size[3]`（0–6）、`color[3]`（0–1 RGB）、可选 `swing`。每人最多 30 个 |
| GET | `/api/models/{id}/download` | 否 | 下载模型 JSON 文件（下载数 +1） |
| DELETE | `/api/models/{id}` | 上传者/管理员 | 删除模型 |

模型 JSON 示例：
```json
{
  "name": "示例 · 白衣剑客",
  "parts": [
    {"name":"左腿","kind":"leg_l","pivot":[-0.13,0.74,0],"offset":[0,0,0],"size":[0.24,0.74,0.26],"color":[0.9,0.9,0.88],"swing":0.55},
    {"name":"右腿","kind":"leg_r","pivot":[0.13,0.74,0],"offset":[0,0,0],"size":[0.24,0.74,0.26],"color":[0.9,0.9,0.88],"swing":0.55},
    {"name":"衣身","kind":"body","pivot":[0,1.1,0],"offset":[0,0,0],"size":[0.56,0.76,0.3],"color":[0.92,0.93,0.95]},
    {"name":"左臂","kind":"arm_l","pivot":[-0.36,1.42,0],"offset":[0,0,0],"size":[0.2,0.72,0.22],"color":[0.88,0.9,0.93],"swing":0.45},
    {"name":"右臂","kind":"arm_r","pivot":[0.36,1.42,0],"offset":[0,0,0],"size":[0.2,0.72,0.22],"color":[0.88,0.9,0.93],"swing":0.45},
    {"name":"头部","kind":"head","pivot":[0,1.84,0],"offset":[0,0,0],"size":[0.48,0.46,0.46],"color":[0.95,0.8,0.66]},
    {"name":"斗笠","kind":"head","pivot":[0,2.16,0],"offset":[0,0,0],"size":[0.86,0.12,0.86],"color":[0.55,0.42,0.26]}
  ]
}
```

```bash
curl -X POST 'http://127.0.0.1:8790/api/models?author=%E5%A2%A8%E5%AE%A2&desc=%E7%99%BD%E8%A1%A3%E5%89%91%E5%AE%A2' \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  --data-binary @my-character.json
# 返回：{"ok":true,"item":{"id":"mdl-1001","name":"示例 · 白衣剑客","parts":7,...}}
curl -OJ http://127.0.0.1:8790/api/models/mdl-1001/download
```

---

## 8. 云存档 `/api/worlds`

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/worlds` | 否 | 云存档列表（`id/name/owner/seed/worldType/mode/size/gzSize/sha256/ts/downloads/downloadUrl`） |
| POST | `/api/worlds/upload?name=存档名&seed=123&worldType=shanshui&mode=survival` | 玩家 | **请求体为存档原始字节**（未压缩 ≤ 16MB；服务器 gzip 后存为 `{id}.gz`） |
| GET | `/api/worlds/{id}/download` | 否 | 下载 gzip 存档（`Content-Type: application/gzip`，下载数 +1） |
| DELETE | `/api/worlds/{id}` | 所有者/管理员 | 删除云存档 |

```bash
curl -X POST 'http://127.0.0.1:8790/api/worlds/upload?name=my-world&seed=20261224&worldType=jiangnan&mode=survival' \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/octet-stream' \
  --data-binary @world.json
curl -OJ http://127.0.0.1:8790/api/worlds/w-1001/download && gunzip w-1001.json.gz
```

---

## 9. 排行榜 `/api/leaderboard`

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/leaderboard?limit=20` | 否 | 排行榜（按 `score` 降序，最多 100） |
| POST | `/api/leaderboard/report` | 玩家 | 上报数据：`{"playtime":1200,"kills":15,"blocks":300,"deaths":2}`。各项取历史最大值（防止刷低分），`score = playtime + kills×10 + blocks×2 − deaths×2` |

```bash
curl http://127.0.0.1:8790/api/leaderboard?limit=10
curl -X POST http://127.0.0.1:8790/api/leaderboard/report -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"playtime":1200,"kills":15,"blocks":300,"deaths":2}'
```

---

## 10. 管理后台接口 `/api/admin/*`

除 `login` 外均需管理身份（管理令牌 `Authorization: Bearer $ADMIN`，或配置的固定 `X-Admin-Token`）。

| 方法 | 路径 | 请求体 / 参数 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/admin/login` | `{"user":"admin","password":"inkrealm-admin"}` | 管理员登录（配置里的 `admin-user/admin-password`，或 `role=admin` 的玩家账号）；返回 12 小时有效的 `token`；同 IP 失败 10 次限流 |
| GET | `/api/admin/overview` | 无 | 系统总览：CPU/内存/磁盘/JVM、在线数、房间数、账号/资源/模型/存档计数、局域网 IP、运行时长、最近审计等 |
| GET | `/api/admin/users?q=关键字` | 可选搜索词 | 玩家列表（角色、封禁状态/原因、在线、注册/最后登录时间） |
| POST | `/api/admin/users/{昵称}/ban` | `{"banned":true,"reason":"违规"}`（`banned:false` 为解封） | 封禁/解封玩家；封禁时立即踢掉其非管理会话；不能封管理员 |
| POST | `/api/admin/users/{昵称}/role` | `{"role":"admin"}` 或 `{"role":"user"}` | 设置玩家角色 |
| GET | `/api/admin/rooms/{id}/logs` | 无 | 房间日志（最近 150 行） |
| POST | `/api/admin/announcements` | `{"title":"标题","text":"内容","pinned":true,"level":"info"}`（`level`∈`info/warn/hot`） | 发布公告 |
| DELETE | `/api/admin/announcements/{id}` | 无 | 删除公告 |
| GET | `/api/admin/feed` | 无 | 查看更新 feed（含最近 20 条历史） |
| POST | `/api/admin/feed` | `{"version":"1.5.0","notes":"更新说明","downloadUrl":"桌面版下载地址","apkUrl":"安卓版下载地址","sha256":"可选","size":0}` | 发布新版本 feed（版本号格式如 `1.5.0`），旧值进 `history` |
| GET | `/api/admin/audit?limit=120` | 可选条数（≤500） | 审计日志（倒序） |
| GET | `/api/admin/masterlog?lines=200` | 可选行数 | 主服务器 `logs/master.log` 尾部 |
| POST | `/api/admin/save` | 无 | 立即落盘当前内存数据（账号/房间/公告/feed 等） |

```bash
# 管理员登录拿令牌
ADMIN=$(curl -s -X POST http://127.0.0.1:8790/api/admin/login \
  -H 'Content-Type: application/json' -d '{"user":"admin","password":"inkrealm-admin"}' \
  | python3 -c "import sys,json;print(json.load(sys.stdin)['token'])")

curl http://127.0.0.1:8790/api/admin/overview -H "Authorization: Bearer $ADMIN"
curl -X POST http://127.0.0.1:8790/api/admin/users/bob/ban -H "Authorization: Bearer $ADMIN" \
  -H 'Content-Type: application/json' -d '{"banned":true,"reason":"破坏秩序"}'
curl -X POST http://127.0.0.1:8790/api/admin/announcements -H "Authorization: Bearer $ADMIN" \
  -H 'Content-Type: application/json' -d '{"title":"开服公告","text":"山河初开，欢迎入画。","pinned":true,"level":"hot"}'
curl -X POST http://127.0.0.1:8790/api/admin/feed -H "Authorization: Bearer $ADMIN" \
  -H 'Content-Type: application/json' \
  -d '{"version":"1.5.0","notes":"山海真境：真实风格世界与明亮天空","downloadUrl":"https://example.com/InkRealm-1.5.0.zip","apkUrl":"https://example.com/InkRealm-1.5.0.apk"}'
```

---

## 11. 错误码约定

| HTTP 状态 | 含义 | 常见 `error` |
| --- | --- | --- |
| 400 | 参数/JSON 错误、校验不通过 | 昵称格式不对、密码长度不符、模型校验失败、版本号格式错误 |
| 401 | 未登录 / 令牌过期 / 密码错误 | 未登录或令牌已过期、账号或密码错误、需要管理员身份 |
| 403 | 无权限 / 账号被封禁 | 只有房主或管理员可以…、账号已被封禁：原因 |
| 404 | 资源不存在 | 房间不存在、模型不存在、云存档不存在、资源不存在 |
| 409 | 冲突 | 世界数量已达上限、端口池已分配完 |
| 413 | 请求体过大 | 文件超过上限 32MB、云存档超过 16MB 上限、模型文件过大（上限 512KB） |
| 429 | 限流/配额 | 尝试次数过多、每位旅人最多创建 3 个世界、每位作者最多上传 30 个模型 |

所有接口均为同步即时落盘（JSON 文件写入 `data/`），异常退出可用 `POST /api/admin/save` 或重启自动加载恢复。