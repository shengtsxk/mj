# 云昭·曦月启动器 · 下载与自动热更新（国内镜像）

> 启动器版本：**v1.4.1（最新，下载加速与增强网络）**、v1.4.0、v1.3.0（旧版留存）  
> 发布仓库：<https://github.com/shengtsxk/mj>  
> 国内加速镜像：**gh-proxy.org**（本机网络实测最快；`ghproxy.net` 作为备用）
>
> 用法：在任意 GitHub 链接前加上 `https://gh-proxy.org/` 即可走国内加速，例如  
> `https://gh-proxy.org/https://github.com/shengtsxk/mj/releases/download/launcher-v1.4.1/YunzhaoXiyue-1.4.1-win-x64-portable.zip`

## v1.4.1 更新要点

- **单文件分段并行下载**：≥2 MB 的文件自动拆成 4 段并发 Range 下载（可在「案头 → 下载与外观 → 单文件分段加速」选关闭 / 4 / 6 / 8 连接），每段独立续传，失败自动轮换镜像，校验通过后拼接；服务器不支持 Range 自动回退单线程。
- **修复大文件超时**：移除旧版 60 秒总时长超时，改为“停滞看门狗”（活跃下载不再被误杀，断流 60 秒才重试并续传）。
- **镜像按实测吞吐排序**：镜像探测直接拉取约 280 KB 的版本清单，同时测延迟与吞吐，健康镜像按速度从快到慢排序。
- **热更新网络增强**：默认清单改为 `gh-proxy.org` 国内镜像，并保留 `raw.githubusercontent.com` / `ghproxy.net` 自动回退；热更包同样支持多镜像与分段下载。
- **安装界面显示实时下载速度**，并保留 1.4.0 全部功能（陶瓦联机、版本隔离、FCL 式加载器、HD770 轻量光影等）。

---

## 一、v1.4.1（推荐，下载加速与增强网络）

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

## 二、v1.4.0（旧版留存）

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

## 三、v1.3.0（旧版留存）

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

## 自动热更新（已上线，v1.4.1）

- 国内镜像清单（v1.4.1 启动器内置默认地址）：  
  <https://gh-proxy.org/https://raw.githubusercontent.com/shengtsxk/mj/main/launcher/hotfix/latest.json>
- 官方清单（备用）：  
  <https://raw.githubusercontent.com/shengtsxk/mj/main/launcher/hotfix/latest.json>
- 热更新包 v1.4.1（清单内 `zipUrl` 指向国内镜像）：  
  <https://gh-proxy.org/https://raw.githubusercontent.com/shengtsxk/mj/main/launcher/hotfix/yunzhao-hotfix-1.4.1.zip>
- 备用镜像（`ghproxy.net`）：  
  <https://ghproxy.net/https://raw.githubusercontent.com/shengtsxk/mj/main/launcher/hotfix/latest.json>

说明：

1. v1.4.0 客户端（若已按上一版说明把更新地址设为国内镜像清单，或网络能直连 raw）启动后会自动发现 v1.4.1 并下载热更包、SHA-256 校验、自动重启生效，无需重新安装。
2. 直接安装 v1.4.1（Windows / Android / Linux / iOS）则已内置镜像优先的热更新地址，无需手动填写。
3. 热更新包 SHA-256：`9b939e73a8cae1511f4425790da2b9727923a56450e68b0d5245e41963732d66`，大小 `2600200` 字节。
