#!/bin/bash
# Builds the InkRealm Android APK with the raw SDK toolchain (aapt2 + javac + d8 + zipalign + apksigner).
# No Gradle is required; the libGDX Android backend AAR and native libs are read from /home/user/android_sdk/m2.
set -e
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SDK="/home/user/android_sdk"
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-34/android.jar"
M2="$SDK/m2"
JDK="/home/user/inkrealm_dl/jdk17"
export JAVA_HOME="$JDK"
JAVAC="$JDK/bin/javac"; JAVA="$JDK/bin/java"; KEYTOOL="$JDK/bin/keytool"
AND="$ROOT/android"; B="$AND/build"
VERSION="$(grep -E '^version=' "$ROOT/core/src/main/resources/version.properties" | cut -d= -f2 | tr -d '\r ')"; [ -z "$VERSION" ] && VERSION="1.9.1"

rm -rf "$B"
mkdir -p "$B/assets" "$B/bundled" "$B/classes" "$B/dex" "$B/gen" "$B/jni"

# 1) launcher icons for all densities from the ink floating-island icon
python3 - "$ROOT/launcher/src/main/resources/ui/icon.png" "$AND/res" <<'PYEOF'
import os, sys
from PIL import Image
src, res = sys.argv[1], sys.argv[2]
img = Image.open(src).convert("RGBA")
for d, s in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
    out = os.path.join(res, "mipmap-" + d); os.makedirs(out, exist_ok=True)
    img.resize((s, s), Image.LANCZOS).save(os.path.join(out, "ic_launcher.png"))
print("icons ok")
PYEOF

# 2) APK assets: core classpath resources at root + bundled initial mods/content
( cd "$B/assets" && unzip -q -o "$ROOT/core/target/inkrealm-core-$VERSION.jar" 'fonts/*' 'ui/*' 'audio/*' 'version.properties' )
mkdir -p "$B/assets/bundled/mods" "$B/assets/bundled/content"
mkdir -p "$B/bundled/mods_tmp"
python3 "$ROOT/_dev/scripts/build-mods.py" "$B/bundled/mods_tmp" > /dev/null
# ASCII entry names inside the APK avoid zip encoding ambiguity across Android AssetManagers; the mod jars keep
# their Chinese display names inside mod.json. AndroidPlatform maps these names when seeding local storage.
cp -f "$B/bundled/mods_tmp/松风雅集.jar" "$B/assets/bundled/mods/songfeng.jar"
cp -f "$B/bundled/mods_tmp/竹月园林.jar" "$B/assets/bundled/mods/zhuyue.jar"
# 1.9.1: 高清云端素材包（9×2048² PNG，共约 144MB），以 --no-compress 存入 APK，使安装包达到 150MB+ 体量
if [ -d "$ROOT/_dev/release/hd-pack" ]; then mkdir -p "$B/assets/hd" && cp -f "$ROOT/_dev/release/hd-pack/"* "$B/assets/hd/"; fi
CONTENT_SRC="$ROOT/_dev/release/InkRealm/content"
if [ -d "$CONTENT_SRC" ]; then cp -f "$CONTENT_SRC"/* "$B/assets/bundled/content/"; fi
[ -f "$B/assets/bundled/content/tips.txt" ] || printf '%s\n' '按住 V 键可向同屋旅人语音传音；按 O 打开社交面板添加好友。' > "$B/assets/bundled/content/tips.txt"
[ -f "$B/assets/bundled/content/motd.txt" ] || printf '%s\n' '云昭·曦月 · 水墨体素沙盒' > "$B/assets/bundled/content/motd.txt"
[ -f "$B/assets/bundled/content/news.json" ] || printf '%s\n' '{"title":"松风入画，墨起山河","text":"青绿山水、墨竹幽岫、寒江雪岭与云梦群岛四卷山河已展开。"}' > "$B/assets/bundled/content/news.json"

# 2.5) keep AndroidManifest version in sync with version.properties (aapt2 does not override explicit manifest values)
BUILD="$(grep -E '^build=' "$ROOT/core/src/main/resources/version.properties" | cut -d= -f2 | tr -d '\r ')"; [ -z "$BUILD" ] && BUILD="192"
sed -i -E "s/android:versionCode=\"[0-9]+\"/android:versionCode=\"$BUILD\"/; s/android:versionName=\"[^\"]*\"/android:versionName=\"$VERSION\"/" "$AND/AndroidManifest.xml"

# 3) compile & link resources with aapt2
"$BT/aapt2" compile --dir "$AND/res" -o "$B/res.zip"
"$BT/aapt2" link -o "$B/base.apk" -I "$PLATFORM" --manifest "$AND/AndroidManifest.xml" -R "$B/res.zip" \
  -A "$B/assets" --java "$B/gen" --min-sdk-version 24 --target-sdk-version 34 \
  --version-code "$BUILD" --version-name "$VERSION" --auto-add-overlay --no-compress

# 4) compile Android glue + shared core against the Android backend
JNIGEN="$ROOT/desktop/target/lib/gdx-jnigen-loader-2.5.2.jar"
SDKJAR="$ROOT/desktop/target/lib/inkrealm-sdk-$VERSION.jar"
# libGDX 1.14's AndroidApplication on SDK>=30 builds AndroidXKeyboardHeightProvider, which needs androidx.core
# (ViewCompat / WindowInsetsCompat / OnApplyWindowInsetsListener). Without it the app crashes on Android 11+.
ANDROIDX="$M2/androidx/core13/classes.jar"
CP="$PLATFORM:$ROOT/desktop/target/lib/gdx-1.14.2.jar:$ROOT/desktop/target/lib/gdx-freetype-1.14.2.jar:$JNIGEN:$M2/aar/classes.jar:$ROOT/core/target/inkrealm-core-$VERSION.jar:$SDKJAR:$ANDROIDX"
find "$AND/src" "$B/gen" "$ROOT/_dev/androidx" -name '*.java' > "$B/sources.txt"
"$JAVAC" -encoding UTF-8 -source 8 -target 8 -Xlint:-options -cp "$CP" -d "$B/classes" @"$B/sources.txt"

# 5) dex with d8
"$BT/d8" --min-api 24 --lib "$PLATFORM" --output "$B/dex" \
  $(find "$B/classes" -name '*.class') \
  "$ROOT/core/target/inkrealm-core-$VERSION.jar" \
  "$ROOT/desktop/target/lib/gdx-1.14.2.jar" "$ROOT/desktop/target/lib/gdx-freetype-1.14.2.jar" "$JNIGEN" "$M2/aar/classes.jar" \
  "$SDKJAR" "$ANDROIDX"

# 5.5) 1.10.11 安卓应用内热更新包：把全部 inkrealm.* 类（核心 + SDK + 安卓胶水/语音/平台）打成独立 dex jar。
# 运行时由 HotBootstrap 的 child-first DexClassLoader 加载，libGDX/Android/AndroidX 仍由主 APK 父加载器提供。
echo "HOT_JAR_BUILD classes..."
rm -rf "$B/hotclass" "$B/hotdex" "$B/hot"
mkdir -p "$B/hotclass" "$B/hotdex" "$B/hot"
( cd "$B/classes" && find inkrealm -name '*.class' -print0 | tar --null -T - -cf - ) | ( cd "$B/hotclass" && tar xf - )
"$BT/d8" --min-api 24 --lib "$PLATFORM" --output "$B/hotdex" \
  $(find "$B/hotclass" -name '*.class') \
  "$ROOT/core/target/inkrealm-core-$VERSION.jar" "$SDKJAR"
( cd "$B/hotdex" && zip -q -j "$B/hot/inkrealm-hot.jar" classes*.dex )
# 1.10.12: 音频随热更包下发（hotassets/audio/*.ogg），AndroidPlatform 启动时解包到 files/hot/assets，
# 旧 APK 热更后也能拿到新版背景音乐与音效。
rm -rf "$B/hotassets" && mkdir -p "$B/hotassets/hotassets/audio"
cp -f "$ROOT/core/src/main/resources/audio/"*.ogg "$B/hotassets/hotassets/audio/"
( cd "$B/hotassets" && zip -q -r "$B/hot/inkrealm-hot.jar" hotassets )
cp -f "$B/hot/inkrealm-hot.jar" "$AND/inkrealm-hot.jar"
if [ -d "$ROOT/_dev/release/InkRealm" ]; then
  mkdir -p "$ROOT/_dev/release/InkRealm/android"
  cp -f "$B/hot/inkrealm-hot.jar" "$ROOT/_dev/release/InkRealm/android/inkrealm-hot.jar"
fi
echo "HOT_JAR_OK $AND/inkrealm-hot.jar $(stat -c%s "$AND/inkrealm-hot.jar") bytes dex=$(ls "$B/hotdex" | tr '\n' ',')"

# 6) native libraries for four ABIs
for abi in arm64-v8a armeabi-v7a x86_64 x86; do
  mkdir -p "$B/jni/lib/$abi"
  unzip -p "$M2/gdx-platform-1.14.2-natives-$abi.jar" libgdx.so > "$B/jni/lib/$abi/libgdx.so"
  unzip -p "$M2/gdx-freetype-platform-1.14.2-natives-$abi.jar" libgdx-freetype.so > "$B/jni/lib/$abi/libgdx-freetype.so"
done

cp -f "$B/base.apk" "$B/unsigned.apk"
( cd "$B/dex" && zip -q -j "$B/unsigned.apk" classes.dex )
( cd "$B/jni" && zip -q -r -0 "$B/unsigned.apk" lib )
"$BT/zipalign" -f -p 4 "$B/unsigned.apk" "$B/aligned.apk"

# 7) sign (release key kept outside the deliverable; same key must be reused for future APK updates)
KS="$ROOT/_dev/keystore/inkrealm.jks"
mkdir -p "$(dirname "$KS")"
if [ ! -f "$KS" ]; then
  "$KEYTOOL" -genkeypair -keystore "$KS" -storepass inkrealm2026 -keypass inkrealm2026 -alias inkrealm \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=InkRealm, OU=Jueshinianhua Studio, O=InkRealm, L=Meizhou, ST=Guangdong, C=CN" > /dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:inkrealm2026 --key-pass pass:inkrealm2026 \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$AND/InkRealm.apk" "$B/aligned.apk"
"$BT/apksigner" verify --verbose --print-certs "$AND/InkRealm.apk" > "$B/verify.txt"
rm -f "$AND/InkRealm.apk.idsig"
echo "APK_OK $AND/InkRealm.apk $(stat -c%s "$AND/InkRealm.apk") bytes version=$VERSION"