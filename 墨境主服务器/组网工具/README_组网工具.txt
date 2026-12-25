墨境 1.9.0 · 组网工具（异地对战/联机）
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
  3) 手机打开墨境 1.9.0 → 联机大厅：自动识别组网 IP → 自动刷新房间 → 自动进入上次世界。
