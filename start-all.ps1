param(
    [switch]$RestartBackend,
    [switch]$NoBrowser
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$WorkspaceRoot = Split-Path -Parent $ProjectRoot
$ComposeFile = Join-Path $WorkspaceRoot "docker-compose.yml"
$EnvFile = Join-Path $ProjectRoot ".env.local"
$BackendDir = Join-Path $ProjectRoot "backend"
$FrontendDir = Join-Path $ProjectRoot "frontend"

function Write-Step([string]$msg) {
    Write-Host "`n==> $msg" -ForegroundColor Cyan
}

function Test-PortOpen([int]$port) {
    try {
        $client = New-Object System.Net.Sockets.TcpClient
        $async = $client.BeginConnect("127.0.0.1", $port, $null, $null)
        $ok = $async.AsyncWaitHandle.WaitOne(300, $false)
        if ($ok -and $client.Connected) {
            $client.EndConnect($async)
            $client.Close()
            return $true
        }
        $client.Close()
        return $false
    } catch {
        return $false
    }
}

function Stop-ProcessOnPort([int]$port) {
    $conns = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    if ($conns) {
        $pids = $conns | Select-Object -ExpandProperty OwningProcess -Unique
        foreach ($procId in $pids) {
            if ($procId -gt 0) {
                Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
                Write-Host "    已停止占用端口 $port 的进程 (PID=$procId)" -ForegroundColor Yellow
            }
        }
        Start-Sleep -Seconds 2
    }
}

function Load-DotEnvLocal([string]$path) {
    $cfg = @{
        DEEPSEEK_ENABLED         = "false"
        DEEPSEEK_API_KEY         = ""
        DEEPSEEK_BASE_URL        = "https://api.deepseek.com"
        DEEPSEEK_MODEL           = "deepseek-chat"
        DEEPSEEK_TIMEOUT_SECONDS = "35"
    }
    if (Test-Path $path) {
        foreach ($rawLine in (Get-Content -Path $path -Encoding UTF8)) {
            $line = $rawLine.Trim()
            if (-not $line -or $line.StartsWith("#")) { continue }
            $idx = $line.IndexOf("=")
            if ($idx -le 0) { continue }
            $k = $line.Substring(0, $idx).Trim()
            $v = $line.Substring($idx + 1).Trim().Trim('"').Trim("'")
            $cfg[$k] = $v
        }
    }
    if ([string]::IsNullOrWhiteSpace($cfg["DEEPSEEK_API_KEY"]) -or $cfg["DEEPSEEK_API_KEY"] -eq "your-deepseek-api-key") {
        $cfg["DEEPSEEK_ENABLED"] = "false"
    }
    return $cfg
}

Write-Host "============================================================" -ForegroundColor Green
Write-Host "  动食健康画像 · 本地一键启动脚本 (MySQL + Spring Boot + Vue)" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green

# 1. 读取 .env.local 配置
Write-Step "1/4 读取 DeepSeek 运行配置"
$cfg = Load-DotEnvLocal $EnvFile
if ($cfg["DEEPSEEK_ENABLED"] -eq "true") {
    $k = $cfg["DEEPSEEK_API_KEY"]
    $masked = if ($k.Length -gt 8) { "$($k.Substring(0,4))****$($k.Substring($k.Length-4))" } else { "已配置" }
    Write-Host "    模式：DeepSeek 在线智能编排（模型：$($cfg['DEEPSEEK_MODEL'])，密钥：$masked）" -ForegroundColor Green
} else {
    Write-Host "    模式：本地规则引擎（未开启或未配置 DEEPSEEK_API_KEY；如需启用请在 .env.local 中配置）" -ForegroundColor Yellow
}

# 2. 启动 Docker & MySQL (3306)
Write-Step "2/4 检查并启动 Docker MySQL (diet-mysql:3306)"
$prevErrAction = $ErrorActionPreference
$ErrorActionPreference = "Continue"

$dockerOk = $false
docker info *>$null
if ($LASTEXITCODE -eq 0) { $dockerOk = $true }

if (-not $dockerOk) {
    $dockerExe = "$env:LOCALAPPDATA\Programs\DockerDesktop\Docker Desktop.exe"
    if (-not (Test-Path $dockerExe)) {
        $dockerExe = "C:\Program Files\Docker\Docker\Docker Desktop.exe"
    }
    if (Test-Path $dockerExe) {
        Write-Host "    正在拉起 Docker Desktop，请稍候..." -ForegroundColor Yellow
        Start-Process -FilePath $dockerExe
        for ($i = 0; $i -lt 45; $i++) {
            Start-Sleep -Seconds 2
            docker info *>$null
            if ($LASTEXITCODE -eq 0) { $dockerOk = $true; break }
        }
    }
}
if (-not $dockerOk) {
    $ErrorActionPreference = $prevErrAction
    throw "未检测到可用的 Docker Engine，请先手动启动 Docker Desktop 后重试。"
}

if (Test-Path $ComposeFile) {
    docker compose -f $ComposeFile up -d 2>&1 | ForEach-Object { Write-Host "    $_" -ForegroundColor Gray }
} else {
    docker start diet-mysql *>$null
}

Write-Host "    等待 MySQL (3306) 就绪..." -NoNewline
$mysqlReady = $false
for ($i = 0; $i -lt 30; $i++) {
    docker exec -e MYSQL_PWD=root diet-mysql mysqladmin ping -uroot --silent *>$null
    if ($LASTEXITCODE -eq 0) { $mysqlReady = $true; break }
    Start-Sleep -Seconds 1
    Write-Host "." -NoNewline
}
Write-Host ""
$ErrorActionPreference = $prevErrAction
if (-not $mysqlReady) {
    throw "MySQL 容器 diet-mysql 未能在 30 秒内就绪，请检查 docker logs diet-mysql。"
}
Write-Host "    MySQL 已就绪 (127.0.0.1:3306)" -ForegroundColor Green

# 3. 启动 Spring Boot 后端 (8088)
Write-Step "3/4 检查并启动 Spring Boot 后端 (8088)"
if ($RestartBackend -and (Test-PortOpen 8088)) {
    Stop-ProcessOnPort 8088
}
if (Test-PortOpen 8088) {
    Write-Host "    后端端口 8088 已在运行（如需应用新 DeepSeek 配置，请加参数 -RestartBackend）" -ForegroundColor Green
} else {
    $RunBackendScript = Join-Path $ProjectRoot "scripts\run-backend.ps1"
    Start-Process -FilePath "powershell.exe" -ArgumentList @("-NoExit", "-ExecutionPolicy", "Bypass", "-File", $RunBackendScript)

    Write-Host "    等待后端 8088 启动..." -NoNewline
    $backendReady = $false
    for ($i = 0; $i -lt 60; $i++) {
        if (Test-PortOpen 8088) { $backendReady = $true; break }
        Start-Sleep -Seconds 1
        Write-Host "." -NoNewline
    }
    Write-Host ""
    if (-not $backendReady) {
        throw "后端 8088 超过 60 秒未就绪，请查看新弹出的后端窗口日志。"
    }
    Write-Host "    Spring Boot 后端已就绪 (http://127.0.0.1:8088)" -ForegroundColor Green
}

# 4. 启动 Vue 3 前端 (5173)
Write-Step "4/4 检查并启动 Vue 3 前端 (5173)"
if (-not (Test-Path (Join-Path $FrontendDir "node_modules"))) {
    Write-Host "    首次启动，正在安装前端依赖 npm install..." -ForegroundColor Yellow
    Push-Location $FrontendDir
    npm install
    Pop-Location
}
if (Test-PortOpen 5173) {
    Write-Host "    前端端口 5173 已在运行" -ForegroundColor Green
} else {
    $feScript = @(
        "`$Host.UI.RawUI.WindowTitle = '动食健康画像 - Vue 3 前端 (5173)'",
        "Set-Location '$FrontendDir'",
        "npm run dev"
    ) -join "; "
    Start-Process -FilePath "powershell.exe" -ArgumentList @("-NoExit", "-ExecutionPolicy", "Bypass", "-Command", $feScript)

    Write-Host "    等待前端 5173 启动..." -NoNewline
    $feReady = $false
    for ($i = 0; $i -lt 30; $i++) {
        if (Test-PortOpen 5173) { $feReady = $true; break }
        Start-Sleep -Seconds 1
        Write-Host "." -NoNewline
    }
    Write-Host ""
    if (-not $feReady) {
        throw "前端 5173 超过 30 秒未就绪，请查看新弹出的前端窗口日志。"
    }
    Write-Host "    Vue 3 前端已就绪 (http://127.0.0.1:5173)" -ForegroundColor Green
}

Write-Host "`n============================================================" -ForegroundColor Green
Write-Host "  全部服务已启动完成！" -ForegroundColor Green
Write-Host "  前端访问地址：http://127.0.0.1:5173" -ForegroundColor White
Write-Host "  后端接口地址：http://127.0.0.1:8088" -ForegroundColor White
Write-Host "  演示账号（密码均为 123456）：" -ForegroundColor White
Write-Host "    - 普通用户（已过冷启动）：user1" -ForegroundColor Gray
Write-Host "    - 普通用户（控糖/冷启动）：user2" -ForegroundColor Gray
Write-Host "    - 认证营养师：dietitian1" -ForegroundColor Gray
Write-Host "    - 系统管理员：admin" -ForegroundColor Gray
Write-Host "============================================================`n" -ForegroundColor Green

if (-not $NoBrowser) {
    Start-Process "http://127.0.0.1:5173"
}
