$ErrorActionPreference = 'Stop'
$adbPath = 'C:/Users/hoang/AppData/Local/Android/Sdk/platform-tools/adb.exe'
$python = (Get-Command python -CommandType Application | Select-Object -First 1).Source
$listeners = [System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
if (@($listeners | Where-Object { $_.Port -eq 18081 }).Count -gt 0) { throw 'Port 18081 is already in use' }
& $adbPath -s emulator-5554 reverse tcp:18081 tcp:18081
if ($LASTEXITCODE -ne 0) { throw 'Could not enable diagnostic forwarding' }
$order = @(1, 4, 8, 8, 4, 1, 4, 1, 8)
$results = @()
$resultPath = Join-Path $PSScriptRoot 'results.json'
if (Test-Path -LiteralPath $resultPath) {
    $saved = Get-Content -LiteralPath $resultPath -Raw | ConvertFrom-Json
    foreach ($entry in $saved) { $results += $entry }
}
$sink = $null
try {
    for ($index = $results.Count; $index -lt $order.Count; $index++) {
        $flows = $order[$index]
        $blocks = 8000 / $flows
        $output = Join-Path $PSScriptRoot ("probe-$index.out.log")
        $errorLog = Join-Path $PSScriptRoot ("probe-$index.err.log")
        $sink = Start-Process -FilePath $python -ArgumentList @('-u', (Join-Path $PSScriptRoot 'tcp-capacity-sink.py'), '--connections', "$flows") -WindowStyle Hidden -PassThru -RedirectStandardOutput $output -RedirectStandardError $errorLog
        $sink.Id | Set-Content -LiteralPath (Join-Path $PSScriptRoot 'active-sink.pid')
        $ready = $false
        for ($attempt = 0; $attempt -lt 30; $attempt++) {
            if ((Get-Content -LiteralPath $output -Raw -ErrorAction SilentlyContinue) -match 'READY') { $ready = $true; break }
            if ($sink.HasExited) { throw "Sink failed: $(Get-Content -LiteralPath $errorLog -Raw)" }
            Start-Sleep -Milliseconds 100
        }
        if (-not $ready) { throw 'TCP sink did not start' }
        $stream = "dd if=/dev/zero bs=65536 count=$blocks 2>/dev/null | nc -q 1 127.0.0.1 18081"
        $command = if ($flows -eq 1) { $stream } else { ((1..$flows | ForEach-Object { "( $stream ) &" }) -join ' ') + ' wait' }
        Write-Output "START probe=$($index+1)/9 connections=$flows totalMiB=500"
        $cpuBefore = @{}
        foreach ($processIdValue in @(24008, 26036)) {
            $process = Get-Process -Id $processIdValue -ErrorAction SilentlyContinue
            if ($process) { $cpuBefore[$processIdValue] = $process.TotalProcessorTime.TotalSeconds }
        }
        $cpuWatch = [Diagnostics.Stopwatch]::StartNew()
        & $adbPath -s emulator-5554 shell $command
        if ($LASTEXITCODE -ne 0) { throw 'TCP sender failed' }
        $cpuSamples = @()
        foreach ($processIdValue in $cpuBefore.Keys) {
            $process = Get-Process -Id $processIdValue -ErrorAction SilentlyContinue
            if ($process) { $cpuSamples += [pscustomobject]@{process=$process.Name; cpuPercentOfOneCore=(100*($process.TotalProcessorTime.TotalSeconds-$cpuBefore[$processIdValue])/$cpuWatch.Elapsed.TotalSeconds)} }
        }
        if (-not $sink.WaitForExit(5000)) { throw 'TCP sink did not finish' }
        $sink.Refresh()
        $stderrText = [string](Get-Content -LiteralPath $errorLog -Raw)
        if (($null -ne $sink.ExitCode -and $sink.ExitCode -ne 0) -or -not [string]::IsNullOrWhiteSpace($stderrText)) { throw "TCP sink failed: $stderrText" }
        $json = Get-Content -LiteralPath $output | Select-Object -Last 1
        $result = $json | ConvertFrom-Json
        if ($result.receivedBytes -ne 524288000 -or $result.connections -ne $flows) { throw 'Incomplete TCP sample' }
        $result | Add-Member -NotePropertyName sampleOrder -NotePropertyValue ($index + 1)
        $result | Add-Member -NotePropertyName hostCpuDuringSender -NotePropertyValue $cpuSamples
        $results += $result
        $results | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $PSScriptRoot 'results.json') -Encoding UTF8
        Write-Output ("DONE connections=$flows payloadMbps=" + [math]::Round($result.payloadMbps, 2) + '; seconds=' + [math]::Round($result.payloadSeconds, 3))
        $sink = $null
        Start-Sleep -Seconds 1
    }
} finally {
    if ($sink -and -not $sink.HasExited) { Stop-Process -Id $sink.Id }
    & $adbPath -s emulator-5554 reverse --remove tcp:18081
}
Write-Output 'TCP_CAPACITY_PROBES_COMPLETE'
