$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$body = @{
    username = 'admin_demo'
    password = 'Admin12345'
    nickname = 'Admin'
} | ConvertTo-Json

try {
    Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8080/api/auth/register' `
        -ContentType 'application/json' -Body $body | Out-Null
    Write-Host 'Registered admin_demo.'
}
catch {
    Write-Host 'admin_demo already exists or registration was rejected; continuing.'
}

& docker compose exec -T mysql mysql -uroot -p123456 -e "UPDATE cinema_auth.app_user SET role='ADMIN' WHERE username='admin_demo';"
if ($LASTEXITCODE -ne 0) {
    Write-Error 'Failed to promote admin_demo to ADMIN'
    exit 1
}

Write-Host 'admin_demo is ADMIN (password Admin12345).'
