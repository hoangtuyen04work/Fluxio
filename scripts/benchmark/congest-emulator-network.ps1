param(
    [ValidateRange(1, 8192)][int]$TrafficMiB = 2048,
    [string]$Adb = 'C:\Users\hoang\AppData\Local\Android\Sdk\platform-tools\adb.exe',
    [string]$Device = 'emulator-5554'
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$output = Join-Path $root 'benchmark-logs'
New-Item -ItemType Directory -Force -Path $output | Out-Null
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$sinkLog = Join-Path $output "congestion-traffic-$stamp.log"
$sinkError = Join-Path $output "congestion-traffic-$stamp.err.log"
$python = (Get-Command python -ErrorAction Stop).Source
$sink = Start-Process -FilePath $python -ArgumentList @((Join-Path $PSScriptRoot 'tcp-sink.py')) `
    -RedirectStandardOutput $sinkLog -RedirectStandardError $sinkError `
    -WindowStyle Hidden -PassThru
try {
    $ready = $false
    for ($attempt = 0; $attempt -lt 20; $attempt++) {
        Start-Sleep -Milliseconds 250
        if ($sink.HasExited) { throw "TCP sink stopped: $(Get-Content $sinkError -Raw)" }
        if ((Get-Content $sinkLog -Raw -ErrorAction SilentlyContinue) -match 'ready 127.0.0.1:18081') {
            $ready = $true
            break
        }
    }
    if (-not $ready) { throw 'TCP sink did not become ready' }

    $route = (& $Adb -s $Device shell ip route get 10.0.2.2) -join ' '
    if ($LASTEXITCODE -ne 0) { throw 'Could not inspect emulator route' }
    Write-Output "Traffic path: $route"
    Write-Output "Generating competing upload traffic. Start the app upload now; press Ctrl+C here when it finishes."
    & $Adb -s $Device shell "dd if=/dev/zero bs=1M count=$TrafficMiB 2>/dev/null | nc 10.0.2.2 18081"
    if ($LASTEXITCODE -ne 0) { throw 'Traffic generator failed' }
} finally {
    [void]$sink.WaitForExit(3000)
    if (-not $sink.HasExited) { Stop-Process -Id $sink.Id -ErrorAction SilentlyContinue }
    Write-Output "Traffic summary: $sinkLog"
}
