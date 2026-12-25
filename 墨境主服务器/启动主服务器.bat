@echo off
chcp 65001 >nul
title 墨境 · 主服务器
cd /d "%~dp0"
set "ROOT=%~dp0"
if exist "%ROOT%runtime-win\bin\java.exe" (set "JAVA=%ROOT%runtime-win\bin\java.exe") else (set "JAVA=java")
echo 正在启动 墨境 · 山河中枢 主服务器...
echo 管理后台: http://127.0.0.1:8790/admin
echo 按 Ctrl+C 或关闭本窗口即停止服务
"%JAVA%" -Xmx256m -Dfile.encoding=UTF-8 -Dinkrealm.master.home="%ROOT%." -jar "%ROOT%InkMaster.jar" --config "%ROOT%conf\master.properties"
pause
