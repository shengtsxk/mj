# 云昭·曦月启动器 · 下载与自动热更新（国内镜像）

> 启动器版本：**v1.4.3（最新，启动提速 / 关闭不关游戏 / 手机自动开引擎）**、v1.4.2、v1.4.1、v1.4.0、v1.3.0（旧版留存）  
> 发布仓库：<https://github.com/shengtsxk/mj>  
> 国内加速镜像：**gh-proxy.org**（本机网络实测最快；`ghproxy.net` 作为备用）
>
> 用法：在任意 GitHub 链接前加上 `https://gh-proxy.org/` 即可走国内加速，例如  
> `https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.3/YunzhaoXiyue-1.4.3-win-x64-portable.zip`

## v1.4.2 更新要点（最新）

- **修复「创建房间后没有邀请码」**：点击「创建房间」后立即生成并展示邀请码（房间码），支持一键复制；无需等到局域网世界被识别（host-ok）才出现。
- **邀请码与实际房间码完全一致**：按陶瓦（Terracotta 0.4.2）的房间码规则生成（34 进制 16 位，且解码值必须能被 7 整除），解决旧版随机码被陶瓦丢弃、另生成随机码导致界面码与真实房间不一致的问题；真实陶瓦组件连续 3 轮验证 `host-ok` 返回码与展示码一致。
- **加入房间输入校验**：自动规范化大小写与 I/O 易混字符；格式错误或不符合陶瓦规则的邀请码会明确报错提示，不再静默加入失败。
- 保留 1.4.1 的分段并行下载、断点续传、吞吐排序镜像与 `gh-proxy.org` 国内热更等全部能力。

---

## v1.4.3 更新要点（最新）

- **启动更快**：文件齐全时不再强制探测全部镜像（旧逻辑每次白等最多 7 秒）；原生库解压加指纹缓存；资源完整性校验加前缀目录时间戳缓存（资源缺失仍能自动发现）；Java 探测命中主版本后提前返回。
- **关闭启动器不再结束游戏**：游戏改为独立进程（detached）启动并直接写日志文件，关掉启动器后游戏继续运行；实测父进程退出后游戏进程仍存活且日志继续输出。
- **手机自动开引擎**：Android 点「启动」自动打开已安装的运行引擎（Pojav 优先，其次 FCL）并带入版本；未安装时自动拉起内置 PojavLauncher 安装，装好返回云昭后自动继续打开引擎。
- 保留 1.4.2 的邀请码修复与 1.4.1 的下载加速/国内镜像热更等能力。

---

## 一、v1.4.3（推荐，启动提速 / 关闭不关游戏 / 手机自动开引擎）

发布页：<https://github.com/shengtsxk/mj/releases/tag/launcher-v1.4.3>

| 平台 | 文件 | 国内镜像直链 | 大小 |
|---|---|---|---|
| Windows x64 便携版 | `YunzhaoXiyue-1.4.3-win-x64-portable.zip` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.3/YunzhaoXiyue-1.4.3-win-x64-portable.zip> | 206 MB |
| Android | `YunzhaoXiyue-1.4.3-android.apk` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.3/YunzhaoXiyue-1.4.3-android.apk> | 157 MB |
| Linux x64 便携版 | `YunzhaoXiyue-1.4.3-linux-x64.tar.gz` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.3/YunzhaoXiyue-1.4.3-linux-x64.tar.gz> | 189 MB |
| iOS Xcode 工程 | `YunzhaoXiyue-1.4.3-ios-xcode-project.zip` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.3/YunzhaoXiyue-1.4.3-ios-xcode-project.zip> | 2.7 MB |

SHA-256：

```
10c349b5d7f719b0c6702c0f358797a40e9607ea872c86042dc4410bc76a0825  YunzhaoXiyue-1.4.3-win-x64-portable.zip
8ca166f42ec824c1be9540654d541e64890358b5f30a2f5e48201ada747c3879  YunzhaoXiyue-1.4.3-android.apk
6e1dd5501d6c56ed9a1a290e1bfaf2c19cdc826248a03cbca1ad06d9d4f5f1c3  YunzhaoXiyue-1.4.3-linux-x64.tar.gz
b627420e19c1c617fb1c9a657bd44970f95f8925bc941a192d13be951c6ac783  YunzhaoXiyue-1.4.3-ios-xcode-project.zip
```

热更新包 `yunzhao-hotfix-1.4.3.zip` SHA-256：`1143b5eb308cece451ed4e9995f6a5adfe2a15104664b941387643d60b20c8c4`（大小 `2607192` 字节）。

---

## 二、v1.4.2（修复联机邀请码）

发布页：<https://github.com/shengtsxk/mj/releases/tag/launcher-v1.4.2>

| 平台 | 文件 | 国内镜像直链 | 大小 |
|---|---|---|---|
| Windows x64 便携版 | `YunzhaoXiyue-1.4.2-win-x64-portable.zip` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.2/YunzhaoXiyue-1.4.2-win-x64-portable.zip> | 206 MB |
| Android | `YunzhaoXiyue-1.4.2-android.apk` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.2/YunzhaoXiyue-1.4.2-android.apk> | 157 MB |
| Linux x64 便携版 | `YunzhaoXiyue-1.4.2-linux-x64.tar.gz` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.2/YunzhaoXiyue-1.4.2-linux-x64.tar.gz> | 189 MB |
| iOS Xcode 工程 | `YunzhaoXiyue-1.4.2-ios-xcode-project.zip` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.2/YunzhaoXiyue-1.4.2-ios-xcode-project.zip> | 2.7 MB |

SHA-256：

```
396277dce77e441f1421469525503760460cf71d3285ea06438ee057cac61eff  YunzhaoXiyue-1.4.2-win-x64-portable.zip
58a79bd5fdaa0a10acb964123a10a51394dbbc1480a1ec2672e651a4a2004a61  YunzhaoXiyue-1.4.2-android.apk
8678527644a259c8c143ce5452615f127767582fcb88e14a2b340f6af78be800  YunzhaoXiyue-1.4.2-linux-x64.tar.gz
d1acae4b8f757f22f9408af05b846b0fcb54f50deca91eb6e4f65f9c4add1e37  YunzhaoXiyue-1.4.2-ios-xcode-project.zip
```

热更新包 `yunzhao-hotfix-1.4.2.zip` SHA-256：`e7352b5163acd89ee536b2d9455887a64132638461559b7cc287b27a486bee32`（清单 `launcher/hotfix/latest.json` 已指向 1.4.2）。

---

## 三、v1.4.1（下载加速与增强网络）


发布页：<https://github.com/shengtsxk/mj/releases/tag/launcher-v1.4.1>

| 平台 | 文件 | 国内镜像直链 | 大小 |
|---|---|---|---|
| Windows x64 便携版 | `YunzhaoXiyue-1.4.1-win-x64-portable.zip` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.1/YunzhaoXiyue-1.4.1-win-x64-portable.zip> | 206 MB |
| Android | `YunzhaoXiyue-1.4.1-android.apk` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.1/YunzhaoXiyue-1.4.1-android.apk> | 157 MB |
| Linux x64 便携版 | `YunzhaoXiyue-1.4.1-linux-x64.tar.gz` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.1/YunzhaoXiyue-1.4.1-linux-x64.tar.gz> | 189 MB |
| iOS Xcode 工程 | `YunzhaoXiyue-1.4.1-ios-xcode-project.zip` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.1/YunzhaoXiyue-1.4.1-ios-xcode-project.zip> | 2.7 MB |

SHA-256：

```
83c12041f99a30e0be266e54120888b82859c18217c003cb2c4ad2f7f2bf4548  YunzhaoXiyue-1.4.1-win-x64-portable.zip
98939822c5c4df537d05337deba64fd9ce9e110bd049b903668a9b3bab908b2d  YunzhaoXiyue-1.4.1-android.apk
50db2bdf0a5cc1ced133bab4648e21b6982d664ac6149c67cece9316cff7797f  YunzhaoXiyue-1.4.1-linux-x64.tar.gz
b4b0a0f1a59372845f8b5ce389e453e53773baf21ea8cafe60b9356fcdd25904  YunzhaoXiyue-1.4.1-ios-xcode-project.zip
```

---

## 四、v1.4.0（旧版留存）

发布页：<https://github.com/shengtsxk/mj/releases/tag/launcher-v1.4.0>

| 平台 | 文件 | 国内镜像直链 | 大小 |
|---|---|---|---|
| Windows x64 便携版 | `YunzhaoXiyue-1.4.0-win-x64-portable.zip` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.0/YunzhaoXiyue-1.4.0-win-x64-portable.zip> | 206 MB |
| Android | `YunzhaoXiyue-1.4.0-android.apk` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.0/YunzhaoXiyue-1.4.0-android.apk> | 157 MB |
| Linux x64 便携版 | `YunzhaoXiyue-1.4.0-linux-x64.tar.gz` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.0/YunzhaoXiyue-1.4.0-linux-x64.tar.gz> | 188 MB |
| iOS Xcode 工程 | `YunzhaoXiyue-1.4.0-ios-xcode-project.zip` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.0/YunzhaoXiyue-1.4.0-ios-xcode-project.zip> | 2.7 MB |

SHA-256：

```
7eb9e299d0c7041a5e69c6d112e9a6c1f7d05ad3099f5e47e4d369d3467e5caa  YunzhaoXiyue-1.4.0-win-x64-portable.zip
160cd4f29838acc9732a5df61dc651c496307ef68664706a52e2ce5aeae9a4a8  YunzhaoXiyue-1.4.0-android.apk
38e95b0c03fa3082607a9dc1f4083f2469cc0de1caa1892b913a338984a5e789  YunzhaoXiyue-1.4.0-linux-x64.tar.gz
05fe74e8eb15fbee52d25a3ebf5336f30ba11758b4971b0e1f7723aa64d02ae4  YunzhaoXiyue-1.4.0-ios-xcode-project.zip
```

---

## 五、v1.3.0（旧版留存）

发布页：<https://github.com/shengtsxk/mj/releases/tag/launcher-v1.3.0>

| 平台 | 文件 | 国内镜像直链 | 大小 |
|---|---|---|---|
| Windows x64 便携版 | `YunzhaoXiyue-1.3.0-win-x64-portable.zip` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.3.0/YunzhaoXiyue-1.3.0-win-x64-portable.zip> | 199 MB |
| Android | `YunzhaoXiyue-1.3.0-android.apk` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.3.0/YunzhaoXiyue-1.3.0-android.apk> | 149 MB |
| Linux x64 便携版 | `YunzhaoXiyue-1.3.0-linux-x64.tar.gz` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.3.0/YunzhaoXiyue-1.3.0-linux-x64.tar.gz> | 179 MB |
| iOS Xcode 工程 | `YunzhaoXiyue-1.3.0-ios-xcode-project.zip` | <https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.3.0/YunzhaoXiyue-1.3.0-ios-xcode-project.zip> | 2.7 MB |

SHA-256：

```
e1e204c84f7a2864b50e20269d5a701b1e8a5a10921ce50c76ddf207b279114c  YunzhaoXiyue-1.3.0-win-x64-portable.zip
cdd718bf86b20344f6ce55807bcb648661e83156d26a08362157f93b4873bb7f  YunzhaoXiyue-1.3.0-android.apk
fc6d4866d18eb25e94d066090585bdc1b0f39eea1a730d2a7233998b0f2115fa  YunzhaoXiyue-1.3.0-linux-x64.tar.gz
d73b99544ceb8cbf5f440a27866ac9c7fa254ad942654dcddde454d30b9a5f9f  YunzhaoXiyue-1.3.0-ios-xcode-project.zip
```

---

## 自动热更新（已上线，v1.4.3）

- 国内镜像清单（v1.4.1 启动器内置默认地址）：  
  <https://gh-proxy.org/https://raw.githubusercontent.com/shengtsxk/mj/main/launcher/hotfix/latest.json>
- 官方清单（备用）：  
  <https://raw.githubusercontent.com/shengtsxk/mj/main/launcher/hotfix/latest.json>
- 热更新包 v1.4.3（清单内 `zipUrl` 指向国内镜像）：  
  <https://gh-proxy.org/https://raw.githubusercontent.com/shengtsxk/mj/main/launcher/hotfix/yunzhao-hotfix-1.4.3.zip>
- 备用镜像（`ghproxy.net`）：  
  <https://ghproxy.net/https://raw.githubusercontent.com/shengtsxk/mj/main/launcher/hotfix/latest.json>

说明：

1. v1.4.2 / v1.4.1 / v1.4.0 客户端启动后会自动发现 v1.4.3 并下载热更包、SHA-256 校验、自动重启生效，无需重新安装。
2. 直接安装 v1.4.3（Windows / Android / Linux / iOS）则已内置镜像优先的热更新地址，无需手动填写。
3. 热更新包 SHA-256：`1143b5eb308cece451ed4e9995f6a5adfe2a15104664b941387643d60b20c8c4`，大小 `2607192` 字节。
