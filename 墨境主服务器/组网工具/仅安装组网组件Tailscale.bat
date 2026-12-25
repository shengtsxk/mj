@echo off
chcp 65001 >nul
title 墨境 · 安装并登录 Tailscale 组网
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
