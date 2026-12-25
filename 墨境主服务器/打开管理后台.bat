@echo off
chcp 65001 >nul
cd /d "%~dp0"
rem 若主服务器没在运行，先把它后台拉起来（已在运行会自动跳过）
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File "%~dp0bin\start-master.ps1"
start "" "http://127.0.0.1:8790/admin"