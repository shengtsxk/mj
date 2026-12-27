#!/bin/bash
# Generates the 「组网工具」 folder (Tailscale auto-setup scripts + phone guide) into the given directory.
set -e
OUT="${1:?usage: build-net-tools.sh <out_dir>}"
mkdir -p "$OUT"

cat > "$OUT/一键组网并启动主服务器.bat" <<'BAT'
@echo off
chcp 65001 >nul
title 云昭·曦月 · 一键组网并启动主服务器
net session >nul 2>&1
if errorlevel 1 (
  powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
  exit /b
)
cd /d "%~dp0"
set "TS=C:\Program Files\Tailscale\tailscale.exe"
if not exist "%TS%" if exist "%~dp0tailscale-setup.exe" (
  echo [1/4] 正在安装 Tailscale 组网组件（静默）...
  start /wait "" "%~dp0tailscale-setup.exe" /quiet /norestart
  timeout /t 6 /nobreak >nul
)
if not exist "%TS%" (
  echo [1/4] 未找到安装包，正在联网下载 Tailscale...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri 'https://pkgs.tailscale.com/stable/tailscale-setup-latest.exe' -OutFile \"$env:TEMP\tailscale-setup.exe\"; Start-Process \"$env:TEMP\tailscale-setup.exe\" -ArgumentList '/quiet','/norestart' -Wait"
  timeout /t 6 /nobreak >nul
)
set "TSIP="
if exist "%TS%" (
  echo [2/4] 正在接入组网（首次会弹出浏览器请登录 Tailscale 账号，手机端登录同一账号即可异地直连）...
  "%TS%" up
  for /f "usebackq delims=" %%i in (`"%TS%" ip -4 2^>nul`) do if not defined TSIP set "TSIP=%%i"
) else (
  echo 未安装成功：请手动安装 https://tailscale.com/download/windows 后重跑本脚本。
)
echo [3/4] 正在放行防火墙端口 8790 / 25601-25620 ...
netsh advfirewall firewall delete rule name="InkRealm Master 8790" >nul 2>&1
netsh advfirewall firewall add rule name="InkRealm Master 8790" dir=in action=allow protocol=TCP localport=8790 >nul 2>&1
netsh advfirewall firewall delete rule name="InkRealm Rooms 25601-25620" >nul 2>&1
netsh advfirewall firewall add rule name="InkRealm Rooms 25601-25620" dir=in action=allow protocol=TCP localport=25601-25620 >nul 2>&1
echo [4/4] 正在启动云昭·曦月主服务器（D:\mj）...
if exist "D:\mj\bin\start-master.ps1" (
  powershell -NoProfile -ExecutionPolicy Bypass -File "D:\mj\bin\start-master.ps1"
) else if exist "%~dp0..\bin\start-master.ps1" (
  powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\bin\start-master.ps1"
) else (
  echo 未找到 D:\mj\bin\start-master.ps1，请先部署主服务器，或直接双击 D:\mj\启动主服务器.bat。
)
echo.
if defined TSIP (
  echo ============================================================
  echo  组网成功！本机 Tailscale 组网 IP: %TSIP%
  echo  手机先安装 Tailscale 并用【同一账号】登录，然后打开云昭·曦月：
  echo    - 联机大厅会自动探测组网地址、刷新房间并进入上次世界；
  echo    - 或手动在大厅地址填: %TSIP%:8790
  echo ============================================================
) else (
  echo 尚未取得组网 IP：请重新运行本脚本并在弹出的浏览器中完成 Tailscale 登录。
)
echo.
pause
BAT

cat > "$OUT/仅安装组网组件Tailscale.bat" <<'BAT'
@echo off
chcp 65001 >nul
title 云昭·曦月 · 安装并登录 Tailscale 组网
net session >nul 2>&1
if errorlevel 1 (
  powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
  exit /b
)
cd /d "%~dp0"
set "TS=C:\Program Files\Tailscale\tailscale.exe"
if not exist "%TS%" if exist "%~dp0tailscale-setup.exe" (
  echo 正在安装 Tailscale ...
  start /wait "" "%~dp0tailscale-setup.exe" /quiet /norestart
  timeout /t 6 /nobreak >nul
)
if not exist "%TS%" (
  echo 正在联网下载 Tailscale ...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri 'https://pkgs.tailscale.com/stable/tailscale-setup-latest.exe' -OutFile \"$env:TEMP\tailscale-setup.exe\"; Start-Process \"$env:TEMP\tailscale-setup.exe\" -ArgumentList '/quiet','/nobreak','/norestart' -Wait"
  timeout /t 6 /nobreak >nul
)
if exist "%TS%" (
  "%TS%" up
  echo 本机组网 IP：
  "%TS%" ip -4
) else (
  echo 安装失败，请手动安装 Tailscale 后重试。
)
pause
BAT

cat > "$OUT/手机端组网说明.txt" <<'TXT'
云昭·曦月 1.9.0 · 手机异地联机组网说明
=====================================

一、为什么手机要装一次 Tailscale？
  Android 系统不允许一个普通 APK 在内部安装并登录第三方 VPN 客户端，
  所以「组网」这一步需要在手机上单独装一次 Tailscale 并登录同一账号；
  装好之后，云昭·曦月 1.9.0 会自动识别组网地址、自动刷新房间、自动进上次的世界。

二、手机步骤（只需做一次）
  1. 安装 Tailscale（任选其一）：
     - 电脑 D:\mj\组网\tailscale-android.apk 传到手机安装；
     - 或在手机应用商店 / 官网下载：https://tailscale.com/download/android
  2. 打开 Tailscale，登录【与电脑一键组网时相同的账号】（邮箱 / Google / Microsoft 皆可）。
  3. 打开 Tailscale 的开关（状态栏出现 VPN 钥匙图标）。
  4. 打开云昭·曦月 InkRealm 1.9.0 → 主菜单「联机大厅」：
     - 大厅地址会自动尝试你手机的 100.x 组网地址；
     - 连上后自动刷新房间列表，并自动进入上次玩过的世界；
     - 第一次进入某台主服务器会要求输入账号（2–16 位）与密码（≥4 位），用于自动开户。
  5. 若自动进入没触发：在「远程联机大厅」填 电脑的组网 IP:8790（电脑运行一键脚本后会显示，形如 100.88.12.34:8790），点「刷新房间」，点选世界 →「连接并启程」。

三、同一 Wi-Fi 时
  不需要 Tailscale。游戏会依次尝试手动地址 → Tailscale IP → 192.168.10.8:8790 → 127.0.0.1:8790。
  也可在左侧直接填：192.168.10.8:25601（房间端口以管理后台显示为准）。

四、关闭自动连服
  联机大厅右侧有按钮「自动连服（上次世界）：开 / 关」，点一下即可切换并自动保存。
TXT

cat > "$OUT/README_组网工具.txt" <<'TXT'
云昭·曦月 1.9.0 · 组网工具（异地对战/联机）
==========================================

本目录内容：
  一键组网并启动主服务器.bat   —— 管理员运行：装 Tailscale → 登录组网 → 放行防火墙 → 启动 D:\mj 主服务器 → 打印 100.x 组网 IP
  仅安装组网组件Tailscale.bat  —— 只装 Tailscale 并执行 tailscale up
  tailscale-setup.exe          —— Tailscale Windows 安装包（若缺失，脚本会自动联网下载）
  tailscale-android.apk        —— （在 D:\mj\组网 提供）手机端安装包
  手机端组网说明.txt            —— 手机安装与自动连服说明

使用顺序：
  1) 电脑右键「以管理员身份运行」一键组网并启动主服务器.bat，浏览器弹出 Tailscale 登录页时完成登录；
  2) 手机装 Tailscale 并登录【同一账号】；
  3) 手机打开云昭·曦月 1.9.0 → 联机大厅：自动识别组网 IP → 自动刷新房间 → 自动进入上次世界。
TXT

# Ensure CRLF + UTF-8 BOM for .bat files so Chinese displays correctly in cmd.exe
python3 - "$OUT" <<'PYEOF'
import os, sys, glob
out = sys.argv[1]
for f in glob.glob(os.path.join(out, '*.bat')):
    data = open(f, 'rb').read().decode('utf-8')
    data = data.replace('\r\n', '\n').replace('\n', '\r\n')
    open(f, 'wb').write(b'\xef\xbb\xbf' + data.encode('utf-8'))
print('net tools written to', out)
PYEOF