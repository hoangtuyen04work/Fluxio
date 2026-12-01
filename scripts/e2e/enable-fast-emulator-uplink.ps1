param(
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [int]$MinioPort = 9000
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $Adb)) { throw "adb not found: $Adb" }

$devices = @(& $Adb devices | Select-String '^emulator-\d+\s+device\b')
if ($devices.Count -ne 1) { throw 'Connect exactly one running Android emulator.' }

$serial = ($devices[0].Line -split '\s+')[0]
& $Adb -s $serial reverse "tcp:$MinioPort" "tcp:$MinioPort"
if ($LASTEXITCODE -ne 0) { throw 'Could not enable adb reverse.' }

Write-Host "MinIO forwarded: emulator 127.0.0.1:$MinioPort -> host 127.0.0.1:$MinioPort"
$env:FLUXIO_STORAGE_PUBLIC_ENDPOINT = "http://127.0.0.1:$MinioPort"
Write-Host "Start the E2E backend in this PowerShell window to sign URLs for $env:FLUXIO_STORAGE_PUBLIC_ENDPOINT"
Write-Host 'Use the debug Android app; keep its backend URL at http://10.0.2.2:8080/'
