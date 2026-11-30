param(
    [switch]$Fresh
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if ($Fresh) {
    Write-Host '==> Stopping containers and removing volumes'
    & docker compose down -v
}
else {
    Write-Host '==> Stopping containers (volumes kept)'
    & docker compose down
}
