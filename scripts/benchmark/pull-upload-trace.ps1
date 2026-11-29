param(
    [string]$Adb = 'C:\Users\hoang\AppData\Local\Android\Sdk\platform-tools\adb.exe',
    [string]$Device = 'emulator-5554'
)

$ErrorActionPreference = 'Stop'
$output = Join-Path (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path 'benchmark-logs'
New-Item -ItemType Directory -Force -Path $output | Out-Null
foreach ($name in @('upload-trace.csv', 'upload-performance.csv', 'android-system.log')) {
    $remote = "/sdcard/Android/data/com.example.fluxio/files/logs/$name"
    & $Adb -s $Device pull $remote (Join-Path $output $name)
    if ($LASTEXITCODE -ne 0) { throw "Could not pull $remote from $Device" }
}
Write-Output "Logs saved in $output"
