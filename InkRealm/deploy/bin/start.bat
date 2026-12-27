@echo off
chcp 65001 >nul
rem 云昭·曦月联机服务器 · Windows 启动脚本（需 Java 17+）
cd /d "%~dp0\..\.."
set "ROOT=%CD%"
if exist "%ROOT%\runtime\bin\java.exe" (
  set "JAVA=%ROOT%\runtime\bin\java.exe"
) else (
  set "JAVA=java"
)
echo 正在启动云昭·曦月联机服务器… 浏览器打开 http://127.0.0.1:8788/ 查看状态
"%JAVA%" -Xms256m -Xmx1G -Dfile.encoding=UTF-8 -jar "%ROOT%\InkServer.jar" --config "%ROOT%\deploy\conf\server.properties" %*
pause
