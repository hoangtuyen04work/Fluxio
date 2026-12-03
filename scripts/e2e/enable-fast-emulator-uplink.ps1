param(
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [ValidateRange(1, 65535)][int]$MinioPort = 9000,
    [switch]$RunBackend,
    [ValidateRange(1, 65535)][int]$BackendPort = 8080
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $Adb)) { throw "adb not found: $Adb" }
if ($RunBackend) {
    $listeners = [System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    if (@($listeners | Where-Object { $_.Port -eq $BackendPort }).Count -gt 0) {
        throw "Backend port $BackendPort is already in use. Stop that backend or choose -BackendPort."
    }
    $maven = (Get-Command mvn -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
}

$devices = @(& $Adb devices | Select-String '^emulator-\d+\s+device\b')
if ($devices.Count -ne 1) { throw 'Connect exactly one running Android emulator.' }

$serial = ($devices[0].Line -split '\s+')[0]
& $Adb -s $serial reverse "tcp:$MinioPort" "tcp:$MinioPort"
if ($LASTEXITCODE -ne 0) { throw 'Could not enable adb reverse.' }

Write-Host "MinIO forwarded: emulator 127.0.0.1:$MinioPort -> host 127.0.0.1:$MinioPort"
$env:FLUXIO_STORAGE_PUBLIC_ENDPOINT = "http://127.0.0.1:$MinioPort"
Write-Host "Use the debug Android app with backend URL http://10.0.2.2:$BackendPort/"
if (-not $RunBackend) {
    Write-Host "Start the E2E backend in this PowerShell window to sign URLs for $env:FLUXIO_STORAGE_PUBLIC_ENDPOINT"
    Write-Host 'Or pass -RunBackend to start Maven with the matching E2E configuration.'
    return
}

$backendRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..\fluxio')).Path
$previousProfile = $env:SPRING_PROFILES_ACTIVE
$previousStoragePort = $env:FLUXIO_STORAGE_PORT
Push-Location -LiteralPath $backendRoot
try {
    $env:SPRING_PROFILES_ACTIVE = 'e2e'
    $env:FLUXIO_STORAGE_PORT = [string]$MinioPort
    & $maven 'spring-boot:run' "-Dspring-boot.run.arguments=--server.port=$BackendPort"
    if ($LASTEXITCODE -ne 0) { throw "E2E backend exited with code $LASTEXITCODE" }
} finally {
    Pop-Location
    $env:SPRING_PROFILES_ACTIVE = $previousProfile
    $env:FLUXIO_STORAGE_PORT = $previousStoragePort
}
