param(
    [switch]$IncludeNacos,
    [switch]$IncludeRedis
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$pidFile = Join-Path $root 'logs\pids.txt'

if (Test-Path $pidFile) {
    Get-Content $pidFile | ForEach-Object {
        if ($_ -match '^\s*([A-Za-z-]+)\s*=\s*(\d+)\s*$') {
            $name = $Matches[1]
            $processId = [int]$Matches[2]
            $process = Get-Process -Id $processId -ErrorAction SilentlyContinue
            if ($process -and $process.ProcessName -eq 'java') {
                Stop-Process -Id $processId -Force
                Write-Host ('Stopped {0} (PID {1})' -f $name, $processId)
            }
            else {
                Write-Host ('Skipped {0} (PID {1}): not a running java process' -f $name, $processId)
            }
        }
    }
    Remove-Item $pidFile -Force
}
else {
    Write-Host 'No logs\pids.txt found; nothing to stop.'
}

if ($IncludeNacos) {
    # Nacos shutdown.cmd relies on find.exe and can pick up Git's find from PATH.
    # Match the Nacos java command line instead.
    $nacosProcesses = @(Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" -ErrorAction SilentlyContinue |
            Where-Object { $_.CommandLine -match 'nacos\.nacos' })
    if ($nacosProcesses.Count -gt 0) {
        foreach ($nacosProcess in $nacosProcesses) {
            Stop-Process -Id $nacosProcess.ProcessId -Force -ErrorAction SilentlyContinue
            Write-Host ('Stopped Nacos (PID {0})' -f $nacosProcess.ProcessId)
        }
    }
    else {
        Write-Host 'Nacos is not running.'
    }
}

if ($IncludeRedis) {
    $redisProcesses = @(Get-Process -Name 'redis-server' -ErrorAction SilentlyContinue)
    if ($redisProcesses.Count -gt 0) {
        foreach ($redisProcess in $redisProcesses) {
            Stop-Process -Id $redisProcess.Id -Force
            Write-Host ('Stopped Redis (PID {0})' -f $redisProcess.Id)
        }
    }
    else {
        Write-Host 'Redis is not running.'
    }
}
