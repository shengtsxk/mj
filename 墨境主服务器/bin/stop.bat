@echo off
chcp 65001 >nul
echo 正在停止所有墨境世界房间与主服务器进程...
taskkill /F /IM java.exe /FI "WINDOWTITLE eq 墨境 · 主服务器*" >nul 2>&1
for /f "tokens=2 delims=," %%p in ('wmic process where "name='java.exe' and commandline like '%%InkMaster.jar%%'" get ProcessId /format:csv 2^>nul ^| findstr /r "[0-9]"') do taskkill /F /PID %%p >nul 2>&1
for /f "tokens=2 delims=," %%p in ('wmic process where "name='java.exe' and commandline like '%%InkServer.jar%%'" get ProcessId /format:csv 2^>nul ^| findstr /r "[0-9]"') do taskkill /F /PID %%p >nul 2>&1
echo 已停止。
pause
