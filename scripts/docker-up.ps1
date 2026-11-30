param(
    [switch]$SkipBuild,
    [int]$TimeoutSeconds = 240
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$docker = Get-Command docker -ErrorAction SilentlyContinue
if (-not $docker) {
    Write-Error 'docker not found in PATH. Start Docker Desktop first.'
    exit 1
}

$ports = @(8080, 8081, 8082, 8083, 8084, 5173)
$conflicts = @()
foreach ($port in $ports) {
    if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) {
        $conflicts += $port
    }
}
if ($conflicts.Count -gt 0) {
    Write-Error ('Ports already in use: ' + ($conflicts -join ', ') + '. Run scripts\stop-all.ps1 first.')
    exit 1
}

$jars = @(
    'cinema-auth\target\cinema-auth-1.0.0.jar',
    'cinema-movie\target\cinema-movie-1.0.0.jar',
    'cinema-order\target\cinema-order-1.0.0.jar',
    'cinema-notification\target\cinema-notification-1.0.0.jar',
    'cinema-gateway\target\cinema-gateway-1.0.0.jar'
)
$missing = @($jars | Where-Object { -not (Test-Path (Join-Path $root $_)) })
if ($missing.Count -gt 0) {
    if ($SkipBuild) {
        Write-Error ('Missing jar(s): ' + ($missing -join ', '))
        exit 1
    }
    $mvn = Get-Command mvn -ErrorAction SilentlyContinue
    if (-not $mvn) {
        Write-Error 'Jar missing and mvn not found in PATH'
        exit 1
    }
    Write-Host '==> Building jars (mvn -DskipTests package)'
    & mvn -q -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        Write-Error 'Build failed'
        exit 1
    }
}

Write-Host '==> Building images and starting containers'
& docker compose up -d --build
if ($LASTEXITCODE -ne 0) {
    Write-Error 'docker compose up failed'
    exit 1
}

Write-Host '==> Waiting for health checks'
$services = @(
    @{ Name = 'gateway';      Port = 8080 },
    @{ Name = 'auth';         Port = 8081 },
    @{ Name = 'movie';        Port = 8082 },
    @{ Name = 'order';        Port = 8083 },
    @{ Name = 'notification'; Port = 8084 }
)
$failed = @()
foreach ($svc in $services) {
    $url = 'http://127.0.0.1:{0}/actuator/health' -f $svc.Port
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    $isUp = $false
    while ((Get-Date) -lt $deadline) {
        try {
            $health = Invoke-RestMethod -Uri $url -TimeoutSec 3
            if ($health.status -eq 'UP') {
                $isUp = $true
                break
            }
        }
        catch { }
        Start-Sleep -Seconds 3
    }
    if ($isUp) {
        Write-Host ('    {0}: UP ({1})' -f $svc.Name, $url)
    }
    else {
        Write-Host ('    {0}: NOT UP ({1})' -f $svc.Name, $url)
        $failed += $svc.Name
    }
}

& docker compose ps
if ($failed.Count -gt 0) {
    Write-Warning ('Services not healthy: ' + ($failed -join ', '))
    Write-Host 'Inspect logs with: docker compose logs <service>'
    exit 1
}

Write-Host ''
Write-Host 'All containers are healthy.'
Write-Host 'Web:        http://localhost:5173'
Write-Host 'Gateway:    http://localhost:8080'
Write-Host 'Nacos:      http://localhost:8849/nacos'
Write-Host 'RabbitMQ:   http://localhost:15673  (guest/guest)'
Write-Host 'MySQL host: 127.0.0.1:3307  Redis host: 127.0.0.1:6380'
Write-Host 'First run:  powershell -ExecutionPolicy Bypass -File scripts\docker-init-admin.ps1'
