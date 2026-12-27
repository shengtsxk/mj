# 云昭·曦月主服务器 · 启动脚本（幂等：主服务器已在运行则直接跳过）
# 用法：pwsh -NoProfile -ExecutionPolicy Bypass -File D:\mj\bin\start-master.ps1
$ErrorActionPreference = 'SilentlyContinue'
$HomeDir = Split-Path -Parent $PSScriptRoot
$logDir = Join-Path $HomeDir 'logs'
if (-not (Test-Path $logDir)) { New-Item -ItemType Directory -Path $logDir -Force | Out-Null }
$log = Join-Path $logDir 'launcher.log'
$stamp = Get-Date -Format 'yyyy-MM-dd HH:mm:ss'

function Test-Health {
  try { $r = Invoke-RestMethod 'http://127.0.0.1:8790/health' -TimeoutSec 2; return ($r.ok -eq $true) } catch { return $false }
}

if (Test-Health) {
  Add-Content -Path $log -Value "[$stamp] 主服务器已在运行，跳过启动" -Encoding UTF8
  exit 0
}

# 主服务器没在运行时，残留的 InkServer 房间进程属于孤儿（会占用 25601+ 端口），先清理再启动
Get-CimInstance Win32_Process -Filter "Name='java.exe' or Name='javaw.exe'" |
  Where-Object { $_.CommandLine -match 'InkServer\.jar' } |
  ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
Start-Sleep -Milliseconds 600

$exe = Join-Path $HomeDir 'runtime-win\bin\javaw.exe'
$jar = Join-Path $HomeDir 'InkMaster.jar'
$conf = Join-Path $HomeDir 'conf\master.properties'
$jargs = @('-Xmx256m', '-Dfile.encoding=UTF-8', "-Dinkrealm.master.home=$HomeDir", '-jar', $jar, '--config', $conf)
Start-Process -FilePath $exe -ArgumentList $jargs -WorkingDirectory $HomeDir -WindowStyle Hidden

$ok = $false
for ($i = 0; $i -lt 40; $i++) {
  Start-Sleep -Milliseconds 500
  if (Test-Health) { $ok = $true; break }
}
Add-Content -Path $log -Value "[$stamp] 启动主服务器：$(if ($ok) { '成功' } else { '失败（20 秒探测无响应）' })" -Encoding UTF8