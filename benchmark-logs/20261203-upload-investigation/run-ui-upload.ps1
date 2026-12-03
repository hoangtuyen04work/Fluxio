param(
    [ValidateSet('NORMAL', 'OPTIMIZED')][string]$Mode,
    [string]$Profile = 'emulator-nat',
    [int]$TimeoutSeconds = 1200
)
$ErrorActionPreference = 'Stop'
$adbPath = 'C:/Users/hoang/AppData/Local/Android/Sdk/platform-tools/adb.exe'
$device = 'emulator-5554'
$remoteLogs = '/sdcard/Android/data/com.example.fluxio/files/logs'
function Invoke-Adb([string[]]$Arguments) {
    $result = & $adbPath -s $device @Arguments
    if ($LASTEXITCODE -ne 0) { throw "adb failed: $($Arguments -join ' ')" }
    return $result
}
function Get-Start {
    $lines = & $adbPath -s $device shell "grep 'run_start,,524288000' $remoteLogs/upload-trace.csv"
    return ($lines | Select-Object -Last 1)
}
$previousStart = Get-Start
Invoke-Adb @('shell', 'input', 'tap', '170', '2265') | Out-Null
$modeY = if ($Mode -eq 'NORMAL') { '760' } else { '930' }
Invoke-Adb @('shell', 'input', 'tap', '500', $modeY) | Out-Null
Invoke-Adb @('shell', 'input', 'tap', '845', '382') | Out-Null
Start-Sleep -Seconds 1
Invoke-Adb @('shell', 'uiautomator', 'dump', '/sdcard/fluxio-perf-picker.xml') | Out-Null
[xml]$ui = (Invoke-Adb @('shell', 'cat', '/sdcard/fluxio-perf-picker.xml')) -join ''
$fileNode = $ui.SelectNodes('//node') | Where-Object { $_.text -eq 'one2one-test-file-500mb (1).bin' } | Select-Object -First 1
if (-not $fileNode) { throw '500 MiB source was not found in file picker' }
$bounds = [regex]::Match($fileNode.bounds, '^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$')
$tapX = [int](([int]$bounds.Groups[1].Value + [int]$bounds.Groups[3].Value) / 2)
$tapY = [int](([int]$bounds.Groups[2].Value + [int]$bounds.Groups[4].Value) / 2)
Invoke-Adb @('shell', 'input', 'tap', "$tapX", "$tapY") | Out-Null
Start-Sleep -Seconds 1
$start = Get-Start
if (-not $start -or $start -eq $previousStart) { throw 'No new 500 MiB upload started' }
$fields = $start.Split(',')
$runId = $fields[1]
if ($fields[2] -ne $Mode) { throw "Upload mode mismatch: expected $Mode, got $($fields[2])" }
[pscustomobject]@{runId=$runId; mode=$Mode; profile=$Profile; startedAt=$fields[0]} |
    Export-Csv -LiteralPath (Join-Path $PSScriptRoot 'run-catalog.csv') -NoTypeInformation -Append -Encoding UTF8
Write-Output "START profile=$Profile mode=$Mode runId=$runId"
$deadline = (Get-Date).AddSeconds($TimeoutSeconds)
$started = Get-Date
$poll = 0
while ((Get-Date) -lt $deadline) {
    $line = (Invoke-Adb @('shell', 'tail', '-n', '1', "$remoteLogs/upload-performance.csv")) -join ''
    if ($line -match $runId) {
        $header = (Invoke-Adb @('shell', 'head', '-n', '1', "$remoteLogs/upload-performance.csv")) -join ''
        $result = ($header + "`n" + $line) | ConvertFrom-Csv
        $result | Export-Csv -LiteralPath (Join-Path $PSScriptRoot 'run-results.csv') -NoTypeInformation -Append -Encoding UTF8
        if ($result.status -ne 'SUCCESS') { throw "Upload failed: $line" }
        Write-Output "DONE profile=$Profile $line"
        exit 0
    }
    if ($poll % 3 -eq 0) {
        $parts = & $adbPath -s $device shell "grep -c ',$runId,.*part_ok,' $remoteLogs/upload-trace.csv"
        Write-Output ("WAIT profile=$Profile mode=$Mode elapsedSeconds=" + [int]((Get-Date)-$started).TotalSeconds + "; completedParts=$parts; C_free_GiB=" + [math]::Round([IO.DriveInfo]::new('C:/').AvailableFreeSpace/1GB, 2))
    }
    if ([IO.DriveInfo]::new('C:/').AvailableFreeSpace -lt 1GB) { throw 'Host SSD reserve below 1 GiB' }
    $poll++
    Start-Sleep -Seconds 10
}
throw "Upload did not finish within $TimeoutSeconds seconds"
