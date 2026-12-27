# 云昭·曦月 · InkRealm Android 版

与桌面版共享 `core` 游戏代码（libGDX），手机端入口位于 `android/src/inkrealm/android/`：

- `MainActivity.java`：`AndroidApplication` 入口，沉浸式横屏，启动时申请麦克风权限，返回键最小化并保留进度。
- `AndroidPlatform.java`：`Platform` 实现，数据写入应用私有目录 `files/`，首次启动从 APK `assets/bundled/` 播种内置模组与卷首语。
- `AndroidVoiceService.java`：16 kHz 单声道 16-bit PCM、40 ms 帧（1280 字节），`AudioRecord` 采集 + `AudioTrack` 播放，与桌面端互通。

## 构建

项目提供不依赖 Gradle 的离线脚本 `_dev/scripts/build-apk.sh`：

```bash
_dev/scripts/build-apk.sh
# -> android/InkRealm.apk（已 zipalign、v2/v3 签名，四 ABI）
```

脚本使用：
- `aapt2` 编译资源并链接清单/Assets（`--no-compress`，`resources.arsc` 保持 Stored 对齐）；
- `javac` 编译 Android 胶水层并引用 `core/target/inkrealm-core-1.0.0.jar`；
- `d8` 将 Android 胶水层、核心游戏 jar、`gdx`、`gdx-freetype`、`gdx-backend-android` 合并为 `classes.dex`；
- 将 `libgdx.so` / `libgdx-freetype.so` 按 `arm64-v8a`、`armeabi-v7a`、`x86_64`、`x86` 打入 `lib/<abi>/`；
- `zipalign` + `apksigner` 签名并输出 `android/InkRealm.apk`。

APK 资源名全部为 ASCII（`songfeng.jar` / `zhuyue.jar` 写入本地时映射为「松风雅集.jar」「竹月园林.jar」），避免 ZIP 中文编码差异。

> 当前构建环境没有 Android 真机/模拟器：APK 已完成签名校验、清单校验、dex 类完整性检查与包结构验证，但未做真机启动测试。