$log = 'E:\cinema-tools\logs\wsl-install.log'
"START $(Get-Date -Format o)" | Out-File -FilePath $log -Encoding utf8
wsl --install --no-distribution --web-download *>> $log
$code = $LASTEXITCODE
"EXIT=$code" | Out-File -FilePath $log -Append -Encoding utf8
