@echo off
chcp 65001 >nul
title 墨境 · 一键组网并启动主服务器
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
echo [4/4] 正在启动墨境主服务器（D:\mj）...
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
  echo  手机先安装 Tailscale 并用【同一账号】登录，然后打开墨境：
  echo    - 联机大厅会自动探测组网地址、刷新房间并进入上次世界；
  echo    - 或手动在大厅地址填: %TSIP%:8790
  echo ============================================================
) else (
  echo 尚未取得组网 IP：请重新运行本脚本并在弹出的浏览器中完成 Tailscale 登录。
)
echo.
pause
