$log = 'E:\cinema-tools\logs\wsl2-install.log'
"START $(Get-Date -Format o)" | Out-File -FilePath $log -Encoding utf8

function Write-Log([string]$Message) {
    $Message | Tee-Object -FilePath $log -Append
}

Write-Log '==> Enabling VirtualMachinePlatform'
dism.exe /online /enable-feature /featurename:VirtualMachinePlatform /all /norestart *>> $log
Write-Log "DISM VirtualMachinePlatform exit=$LASTEXITCODE"

Write-Log '==> Enabling Microsoft-Windows-Subsystem-Linux'
dism.exe /online /enable-feature /featurename:Microsoft-Windows-Subsystem-Linux /all /norestart *>> $log
Write-Log "DISM WSL exit=$LASTEXITCODE"

$msix = Get-ChildItem 'E:\cinema-tools\tools\wsl\*.msix' | Select-Object -First 1
if (-not $msix) {
    Write-Log 'ERROR: WSL msix not found'
    exit 1
}
$bundle = 'E:\cinema-tools\tools\wsl\wsl.msixbundle'
Copy-Item $msix.FullName $bundle -Force

Write-Log '==> Installing WSL package'
try {
    Add-AppxPackage -Path $bundle -ErrorAction Stop
    Write-Log 'Add-AppxPackage OK'
}
catch {
    Write-Log ('Add-AppxPackage failed: ' + $_.Exception.Message)
}

Write-Log 'DONE'
