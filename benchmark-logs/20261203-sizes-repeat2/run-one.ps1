param(
    [Parameter(Mandatory=$true)][ValidateSet('NORMAL','OPTIMIZED')][string]$Mode,
    [Parameter(Mandatory=$true)][ValidateSet(10,50,100,500)][int]$SizeMiB,
    [Parameter(Mandatory=$true)][ValidateSet(1,2)][int]$Repeat,
    [Parameter(Mandatory=$true)][int]$SampleOrder
)
$ErrorActionPreference = 'Stop'
$adbPath = 'C:/Users/hoang/AppData/Local/Android/Sdk/platform-tools/adb.exe'
$remoteLogs = '/sdcard/Android/data/com.example.fluxio/files/logs'
$sources = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'source-files.json') -Raw | ConvertFrom-Json
$source = $sources | Where-Object { $_.sizeMiB -eq $SizeMiB }
if (@($source).Count -ne 1) { throw 'Expected exactly one source matching this size' }

function Invoke-Adb([string[]]$Arguments) {
    $result = & $adbPath -s emulator-5554 @Arguments
    if ($LASTEXITCODE -ne 0) { throw "adb failed: $($Arguments -join ' ')" }
    return $result
}
function Get-Ui {
    for ($attempt = 0; $attempt -lt 4; $attempt++) {
        $dump = (Invoke-Adb @('shell','uiautomator','dump','/sdcard/fluxio-sizes-current.xml')) -join ''
        if ($dump -match 'dumped to:') {
            [xml]$tree = (Invoke-Adb @('shell','cat','/sdcard/fluxio-sizes-current.xml')) -join ''
            return ,$tree
        }
        Start-Sleep -Milliseconds 500
    }
    throw 'Could not get a fresh UI snapshot'
}
function Tap-Node($Node) {
    if (-not $Node) { throw 'Target UI element is missing' }
    $bounds = [regex]::Match($Node.bounds, '^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$')
    if (-not $bounds.Success) { throw 'Target has invalid bounds' }
    $x = [int](([int]$bounds.Groups[1].Value + [int]$bounds.Groups[3].Value) / 2)
    $y = [int](([int]$bounds.Groups[2].Value + [int]$bounds.Groups[4].Value) / 2)
    if ($y -lt 64 -or $y -gt 2330) { throw 'Target is outside the usable screen' }
    Invoke-Adb @('shell','input','tap',"$x","$y") | Out-Null
}
function Get-LastStart {
    $lines = & $adbPath -s emulator-5554 shell "grep 'run_start,,$($source.fileSizeBytes),' $remoteLogs/upload-trace.csv"
    return ($lines | Select-Object -Last 1)
}

$previousStart = Get-LastStart
Invoke-Adb @('shell','input','tap','170','2265') | Out-Null
$ui = Get-Ui
$modePattern = if ($Mode -eq 'NORMAL') { '^Upload bình thường' } else { '^Upload tối ưu' }
$modeNode = $ui.SelectNodes('//node') | Where-Object { $_.package -eq 'com.example.fluxio' -and $_.text -match $modePattern } | Select-Object -First 1
Tap-Node $modeNode
$uploadButton = $ui.SelectNodes('//node') | Where-Object { $_.package -eq 'com.example.fluxio' -and $_.text -eq 'Tải file lên' } | Select-Object -First 1
Tap-Node $uploadButton
$picker = Get-Ui
$listButton = $picker.SelectNodes('//node') | Where-Object { $_.'content-desc' -eq 'List view' } | Select-Object -First 1
if ($listButton) {
    Tap-Node $listButton
    $picker = Get-Ui
}
$fileNode = $picker.SelectNodes('//node') | Where-Object { $_.text -eq $source.fileName } | Select-Object -First 1
if (-not $fileNode) { throw "Source not found in picker: $($source.fileName)" }
Tap-Node $fileNode
Start-Sleep -Milliseconds 300
$started = $null
for ($attempt = 0; $attempt -lt 10; $attempt++) {
    $started = Get-LastStart
    if ($started -and $started -ne $previousStart) { break }
    Start-Sleep -Milliseconds 300
}
if (-not $started -or $started -eq $previousStart) { throw 'No new upload started' }
$fields = $started.Split(',')
$runId = $fields[1]
if ($fields[2] -ne $Mode) { throw "Mode mismatch: expected $Mode, got $($fields[2])" }
[pscustomobject]@{sampleOrder=$SampleOrder;sizeMiB=$SizeMiB;fileSizeBytes=$source.fileSizeBytes;fileName=$source.fileName;mode=$Mode;repeat=$Repeat;runId=$runId;startedAtUtc=$fields[0];profile='adb-reverse-d-drive';account='benchsizes1203'} |
    Export-Csv -LiteralPath (Join-Path $PSScriptRoot 'run-catalog.csv') -NoTypeInformation -Append -Encoding UTF8
Write-Output "START sample=$SampleOrder/16 sizeMiB=$SizeMiB mode=$Mode repeat=$Repeat runId=$runId"
$watch = [Diagnostics.Stopwatch]::StartNew()
$lastProgress = -30
while ($watch.Elapsed.TotalSeconds -lt 300) {
    $line = (Invoke-Adb @('shell','tail','-n','1',"$remoteLogs/upload-performance.csv")) -join ''
    if ($line -match $runId) {
        $header = (Invoke-Adb @('shell','head','-n','1',"$remoteLogs/upload-performance.csv")) -join ''
        $result = ($header + "`n" + $line) | ConvertFrom-Csv
        $result | Export-Csv -LiteralPath (Join-Path $PSScriptRoot 'run-results.csv') -NoTypeInformation -Append -Encoding UTF8
        if ($result.status -ne 'SUCCESS' -or [long]$result.fileSizeBytes -ne [long]$source.fileSizeBytes -or $result.fileName -ne $source.fileName) { throw "Measured upload failed or source mismatch: $line" }
        Write-Output "DONE sample=$SampleOrder/16 sizeMiB=$SizeMiB mode=$Mode repeat=$Repeat durationMs=$($result.durationMillis) throughputMbps=$($result.throughputMbps) fileId=$($result.fileId)"
        exit 0
    }
    if ($watch.Elapsed.TotalSeconds - $lastProgress -ge 30) {
        Write-Output ("WAIT sizeMiB=$SizeMiB mode=$Mode elapsedSeconds=" + [int]$watch.Elapsed.TotalSeconds)
        $lastProgress = $watch.Elapsed.TotalSeconds
    }
    if ([IO.DriveInfo]::new('C:/').AvailableFreeSpace -lt 750MB -or [IO.DriveInfo]::new('D:/').AvailableFreeSpace -lt 2GB) { throw 'Insufficient disk reserve; stopped before next sample' }
    Start-Sleep -Seconds 1
}
throw 'Measured upload exceeded five minutes'
