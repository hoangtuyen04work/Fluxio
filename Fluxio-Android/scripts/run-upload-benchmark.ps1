param(
    [string]$Adb = 'C:\Users\hoang\AppData\Local\Android\Sdk\platform-tools\adb.exe'
)

$ErrorActionPreference = 'Stop'
$csv = '/sdcard/Android/data/com.example.fluxio/files/logs/upload-performance.csv'

function Invoke-Adb([string[]]$Arguments) {
    & $Adb @Arguments
    if ($LASTEXITCODE -ne 0) { throw "adb failed: $($Arguments -join ' ')" }
}

function Test-RemoteFile([string]$Path) {
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'SilentlyContinue'
    & $Adb shell ls $Path *> $null
    $exists = $LASTEXITCODE -eq 0
    $ErrorActionPreference = $previous
    return $exists
}

function Get-ResultCount {
    if (-not (Test-RemoteFile $csv)) { return 0 }
    $line = (Invoke-Adb @('shell', 'wc', '-l', $csv) | Select-Object -Last 1)
    $count = [int]([regex]::Match($line, '^\s*(\d+)').Groups[1].Value)
    return [Math]::Max(0, $count - 1)
}

function Get-UiXml {
    Invoke-Adb @('shell', 'uiautomator', 'dump', '/sdcard/fluxio-benchmark-ui.xml') | Out-Null
    return (Invoke-Adb @('shell', 'cat', '/sdcard/fluxio-benchmark-ui.xml')) -join ''
}

function Set-EditText([int]$Index, [string]$Value) {
    $xml = Get-UiXml
    $nodes = @([regex]::Matches($xml, '<node[^>]*class="android.widget.EditText"[^>]*>'))
    if ($nodes.Count -le $Index) { throw "EditText index $Index was not found" }
    $bounds = [regex]::Match($nodes[$Index].Value, 'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')
    $x = [int](([int]$bounds.Groups[1].Value + [int]$bounds.Groups[3].Value) / 2)
    $y = [int](([int]$bounds.Groups[2].Value + [int]$bounds.Groups[4].Value) / 2)
    Invoke-Adb @('shell', 'input', 'tap', "$x", "$y") | Out-Null
    Start-Sleep -Milliseconds 300
    Invoke-Adb @('shell', 'input', 'keycombination', '113', '29') | Out-Null
    Invoke-Adb @('shell', 'input', 'text', $Value) | Out-Null
}

function Ensure-SignedIn {
    $xml = Get-UiXml
    if ($xml -match 'CLOUD FILE TRANSFER') {
        Write-Output 'LOGIN restoring session after app restart'
        Set-EditText -Index 0 -Value 'http://10.0.2.2:8080/'
        Set-EditText -Index 1 -Value 'fluxio'
        Set-EditText -Index 2 -Value 'fluxio-local-password'
        Invoke-Adb @('shell', 'input', 'keyevent', '66') | Out-Null
        Start-Sleep -Seconds 5
        if ((Get-UiXml) -match 'CLOUD FILE TRANSFER') { throw 'Could not restore the Fluxio login session' }
    }
}

function Start-Upload([string]$Mode, [string]$Query, [int]$SelectY) {
    $modeY = if ($Mode -eq 'NORMAL') { '760' } else { '930' }
    Invoke-Adb @('shell', 'input', 'keyevent', '111') | Out-Null
    Start-Sleep -Milliseconds 400
    Invoke-Adb @('shell', 'input', 'tap', '170', '2250') | Out-Null
    Start-Sleep -Milliseconds 700
    Invoke-Adb @('shell', 'input', 'tap', '500', $modeY) | Out-Null
    Start-Sleep -Milliseconds 600
    Invoke-Adb @('shell', 'input', 'tap', '900', '2010') | Out-Null
    Start-Sleep -Seconds 2
    Invoke-Adb @('shell', 'input', 'tap', '890', '125') | Out-Null
    Start-Sleep -Milliseconds 600
    Invoke-Adb @('shell', 'input', 'tap', '950', '125') | Out-Null
    Start-Sleep -Milliseconds 300
    Invoke-Adb @('shell', 'input', 'text', $Query) | Out-Null
    Invoke-Adb @('shell', 'input', 'keyevent', '66') | Out-Null
    Start-Sleep -Seconds 2
    Invoke-Adb @('shell', 'input', 'tap', '500', "$SelectY") | Out-Null
}

function Wait-Upload([int]$Before, [int]$TimeoutSeconds) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 10
        $after = Get-ResultCount
        if ($after -gt $Before) { return $after }
    }
    throw "Upload did not append a CSV row within $TimeoutSeconds seconds"
}

$files = @(
    @{ Label = '10 MiB'; Bytes = 10485760; Query = '10mb'; SelectY = 260; Timeout = 180 },
    @{ Label = '50 MiB'; Bytes = 52428800; Query = '50mb'; SelectY = 260; Timeout = 420 },
    @{ Label = '100 MiB'; Bytes = 104857600; Query = '100mb'; SelectY = 260; Timeout = 720 },
    @{ Label = '500 MiB'; Bytes = 524288000; Query = '500mb'; SelectY = 450; Timeout = 1800 },
    @{ Label = '1.3 GB'; Bytes = 1358121652; Query = '3dicons'; SelectY = 260; Timeout = 3600 }
)

if (Test-RemoteFile $csv) {
    $existingCsv = (Invoke-Adb @('shell', 'cat', $csv)) -join "`n"
    $existing = @($existingCsv | ConvertFrom-Csv)
} else {
    $existing = @()
}
$runs = foreach ($file in $files) {
    $normalDone = @($existing | Where-Object { $_.mode -eq 'NORMAL' -and [long]$_.fileSizeBytes -eq $file.Bytes }).Count
    $optimizedDone = @($existing | Where-Object { $_.status -eq 'SUCCESS' -and $_.mode -eq 'OPTIMIZED' -and [long]$_.fileSizeBytes -eq $file.Bytes }).Count
    if ($normalDone -lt 1) {
        [pscustomobject]@{ Mode = 'NORMAL'; File = $file }
    }
    $optimizedMissing = [Math]::Max(0, 3 - $optimizedDone)
    if ($optimizedMissing -gt 0) {
        1..$optimizedMissing | ForEach-Object {
            [pscustomobject]@{ Mode = 'OPTIMIZED'; File = $file }
        }
    }
}

foreach ($run in $runs) {
    Ensure-SignedIn
    $before = Get-ResultCount
    Write-Output "START mode=$($run.Mode) file=$($run.File.Label) row=$($before + 1)"
    Start-Upload -Mode $run.Mode -Query $run.File.Query -SelectY $run.File.SelectY
    $after = Wait-Upload -Before $before -TimeoutSeconds $run.File.Timeout
    $last = Invoke-Adb @('shell', 'tail', '-n', '1', $csv)
    Write-Output "DONE rows=$after $last"
    if ($run.Mode -eq 'NORMAL' -and $run.File.Bytes -ge 104857600) {
        Start-Sleep -Seconds 20
    } else {
        Start-Sleep -Seconds 3
    }
}

Write-Output "BENCHMARK_COMPLETE rows=$(Get-ResultCount)"
