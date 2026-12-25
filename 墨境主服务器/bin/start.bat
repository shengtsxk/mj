@echo off
chcp 65001 >nul
title 墨境 · 主服务器
cd /d "%~dp0.."
set "ROOT=%~dp0.."
if exist "%ROOT%\runtime-win\bin\java.exe" (set "JAVA=%ROOT%\runtime-win\bin\java.exe") else (set "JAVA=java")
"%JAVA%" -Xmx256m -Dfile.encoding=UTF-8 -Dinkrealm.master.home="%ROOT%" -jar "%ROOT%\InkMaster.jar" --config "%ROOT%\conf\master.properties" %*
pause
