$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$ProjectRoot = Split-Path -Parent $ScriptDir
$BackendDir = Join-Path $ProjectRoot "backend"
$EnvFile = Join-Path $ProjectRoot ".env.local"

$Host.UI.RawUI.WindowTitle = "动食健康画像 - Spring Boot 后端 (8088)"

$env:DEEPSEEK_ENABLED = "false"
if (Test-Path $EnvFile) {
    foreach ($rawLine in (Get-Content -Path $EnvFile -Encoding UTF8)) {
        $line = $rawLine.Trim()
        if (-not $line -or $line.StartsWith("#")) { continue }
        $idx = $line.IndexOf("=")
        if ($idx -le 0) { continue }
        $k = $line.Substring(0, $idx).Trim()
        $v = $line.Substring($idx + 1).Trim().Trim('"').Trim("'")
        [Environment]::SetEnvironmentVariable($k, $v, "Process")
    }
}

if ([string]::IsNullOrWhiteSpace($env:DEEPSEEK_API_KEY) -or $env:DEEPSEEK_API_KEY -eq "your-deepseek-api-key") {
    $env:DEEPSEEK_ENABLED = "false"
}

Write-Host "====================================================" -ForegroundColor Cyan
Write-Host "  Spring Boot 后端启动中 (端口 8088)" -ForegroundColor Cyan
Write-Host "  DEEPSEEK_ENABLED = $($env:DEEPSEEK_ENABLED)" -ForegroundColor Gray
if ($env:DEEPSEEK_ENABLED -eq "true") {
    Write-Host "  DEEPSEEK_MODEL   = $($env:DEEPSEEK_MODEL)" -ForegroundColor Green
}
Write-Host "====================================================" -ForegroundColor Cyan

Set-Location $BackendDir
mvn spring-boot:run
