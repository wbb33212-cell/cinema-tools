$log = 'E:\cinema-tools\logs\docker-install.log'
"START $(Get-Date -Format o)" | Out-File -FilePath $log -Encoding utf8

$exe = Get-ChildItem 'E:\cinema-tools\tools\docker\*.exe' | Select-Object -First 1
if (-not $exe) {
    "ERROR: installer not found" | Out-File -FilePath $log -Append
    exit 1
}

"Installer: $($exe.FullName)" | Out-File -FilePath $log -Append
$process = Start-Process -FilePath $exe.FullName `
    -ArgumentList 'install', '--quiet', '--accept-license', '--backend=wsl-2' `
    -Wait -PassThru
"EXIT=$($process.ExitCode)" | Out-File -FilePath $log -Append
