param(
    [switch]$StopMysql
)

[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

function Stop-ProcessOnPort([int]$port, [string]$label) {
    $conns = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    if ($conns) {
        $pids = $conns | Select-Object -ExpandProperty OwningProcess -Unique
        foreach ($procId in $pids) {
            if ($procId -gt 0) {
                Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
                Write-Host "已停止 $label (端口 $port, PID=$procId)" -ForegroundColor Yellow
            }
        }
    } else {
        Write-Host "$label (端口 $port) 当前未运行" -ForegroundColor Gray
    }
}

Write-Host "正在停止动食健康画像本地前后端服务..." -ForegroundColor Cyan
Stop-ProcessOnPort 5173 "Vue 3 前端"
Stop-ProcessOnPort 8088 "Spring Boot 后端"

if ($StopMysql) {
    docker stop diet-mysql *>$null
    Write-Host "已停止 MySQL 容器 (diet-mysql)" -ForegroundColor Yellow
} else {
    Write-Host "已保留 MySQL 容器 (diet-mysql) 运行以便下次秒启；如需一并停止请加参数 -StopMysql" -ForegroundColor Gray
}
