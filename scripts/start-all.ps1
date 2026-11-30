param(
    [switch]$SkipBuild,
    [switch]$NoNacos,
    [int]$TimeoutSeconds = 90
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$logDir = Join-Path $root 'logs'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null

$services = @(
    @{ Name = 'auth';         Port = 8081; Jar = 'cinema-auth\target\cinema-auth-1.0.0.jar' },
    @{ Name = 'movie';        Port = 8082; Jar = 'cinema-movie\target\cinema-movie-1.0.0.jar' },
    @{ Name = 'order';        Port = 8083; Jar = 'cinema-order\target\cinema-order-1.0.0.jar' },
    @{ Name = 'notification'; Port = 8084; Jar = 'cinema-notification\target\cinema-notification-1.0.0.jar' },
    @{ Name = 'gateway';      Port = 8080; Jar = 'cinema-gateway\target\cinema-gateway-1.0.0.jar' }
)

function Test-PortOpen([int]$Port) {
    return [bool](Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
}

Write-Host '==> Checking prerequisites'
$java = Get-Command java -ErrorAction SilentlyContinue
if (-not $java) {
    Write-Error 'java not found in PATH'
    exit 1
}
if (-not $NoNacos -and -not $env:JAVA_HOME) {
    Write-Warning 'JAVA_HOME is not set; Nacos startup.cmd may fail.'
}

foreach ($svc in $services) {
    if (Test-PortOpen $svc.Port) {
        Write-Error ("Port {0} ({1}) is already in use. Run scripts\stop-all.ps1 first." -f $svc.Port, $svc.Name)
        exit 1
    }
}

$missing = @($services | Where-Object { -not (Test-Path (Join-Path $root $_.Jar)) })
if ($missing.Count -gt 0) {
    if ($SkipBuild) {
        Write-Error ('Missing jar(s): ' + (($missing | ForEach-Object { $_.Jar }) -join ', '))
        exit 1
    }
    $mvn = Get-Command mvn -ErrorAction SilentlyContinue
    if (-not $mvn) {
        Write-Error 'Jar missing and mvn not found in PATH'
        exit 1
    }
    Write-Host '==> Building (mvn -DskipTests package)'
    Push-Location $root
    & mvn -q -DskipTests package
    $buildCode = $LASTEXITCODE
    Pop-Location
    if ($buildCode -ne 0) {
        Write-Error 'Build failed'
        exit 1
    }
}

$redisDir = Join-Path $root 'tools\redis'
$redisServer = Join-Path $redisDir 'redis-server.exe'
if (-not (Test-PortOpen 6379)) {
    if (-not (Test-Path $redisServer)) {
        Write-Error "Redis not found: $redisServer"
        exit 1
    }
    Write-Host '==> Starting Redis'
    Start-Process -FilePath $redisServer -ArgumentList 'redis.conf' `
        -WorkingDirectory $redisDir -WindowStyle Hidden
    $deadline = (Get-Date).AddSeconds(30)
    while (-not (Test-PortOpen 6379)) {
        if ((Get-Date) -gt $deadline) {
            Write-Error 'Redis did not open port 6379 within 30s'
            exit 1
        }
        Start-Sleep -Seconds 1
    }
}

if (-not $NoNacos) {
    if (-not (Test-PortOpen 8848)) {
        Write-Host '==> Starting Nacos (standalone)'
        $startup = Join-Path $root 'tools\nacos\bin\startup.cmd'
        if (-not (Test-Path $startup)) {
            Write-Error "Nacos startup.cmd not found: $startup"
            exit 1
        }
        Start-Process -FilePath $startup -ArgumentList '-m', 'standalone' `
            -WorkingDirectory (Split-Path $startup) -WindowStyle Hidden
        $deadline = (Get-Date).AddSeconds(90)
        while (-not (Test-PortOpen 8848)) {
            if ((Get-Date) -gt $deadline) {
                Write-Error 'Nacos did not open port 8848 within 90s'
                exit 1
            }
            Start-Sleep -Seconds 2
        }
        Start-Sleep -Seconds 5
    }
    Write-Host '==> Nacos mode (service discovery + shared config)'
    $env:NACOS_ENABLED = 'true'
    Remove-Item Env:AUTH_SERVICE_URI -ErrorAction SilentlyContinue
    Remove-Item Env:MOVIE_SERVICE_URI -ErrorAction SilentlyContinue
    Remove-Item Env:ORDER_SERVICE_URI -ErrorAction SilentlyContinue
    Remove-Item Env:NOTIFICATION_SERVICE_URI -ErrorAction SilentlyContinue
    Remove-Item Env:MOVIE_SERVICE_URL -ErrorAction SilentlyContinue
}
else {
    Write-Host '==> Static URL mode (Nacos discovery disabled)'
    $env:NACOS_ENABLED = 'false'
    $env:AUTH_SERVICE_URI = 'http://127.0.0.1:8081'
    $env:MOVIE_SERVICE_URI = 'http://127.0.0.1:8082'
    $env:ORDER_SERVICE_URI = 'http://127.0.0.1:8083'
    $env:NOTIFICATION_SERVICE_URI = 'http://127.0.0.1:8084'
    $env:MOVIE_SERVICE_URL = 'http://127.0.0.1:8082'
}

$pidLines = @()
foreach ($svc in $services) {
    $jar = Join-Path $root $svc.Jar
    $outLog = Join-Path $logDir ($svc.Name + '.out.log')
    $errLog = Join-Path $logDir ($svc.Name + '.err.log')
    Write-Host ("==> Starting {0} on {1}" -f $svc.Name, $svc.Port)
    $process = Start-Process -FilePath $java.Source -ArgumentList @('-jar', $jar) `
        -WorkingDirectory $root -RedirectStandardOutput $outLog -RedirectStandardError $errLog `
        -WindowStyle Hidden -PassThru
    $pidLines += ('{0}={1}' -f $svc.Name, $process.Id)
}
Set-Content -Path (Join-Path $logDir 'pids.txt') -Value $pidLines -Encoding ASCII

Write-Host '==> Waiting for health checks'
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
        Start-Sleep -Seconds 2
    }
    if ($isUp) {
        Write-Host ('    {0}: UP ({1})' -f $svc.Name, $url)
    }
    else {
        Write-Host ('    {0}: NOT UP ({1})' -f $svc.Name, $url)
        $failed += $svc.Name
    }
}

if ($failed.Count -gt 0) {
    Write-Warning ('Services not healthy: ' + ($failed -join ', '))
    foreach ($name in $failed) {
        $errLog = Join-Path $logDir ($name + '.err.log')
        if (Test-Path $errLog) {
            Write-Host ("---- {0}.err.log (tail) ----" -f $name)
            Get-Content $errLog -Tail 20
        }
    }
    exit 1
}

Write-Host ''
Write-Host 'All services are UP. PIDs: logs\pids.txt'
if (-not $NoNacos) {
    Write-Host 'Nacos console: http://127.0.0.1:8848/nacos'
}
Write-Host 'Frontend: cd cinema-web; npm install; npm run dev'
