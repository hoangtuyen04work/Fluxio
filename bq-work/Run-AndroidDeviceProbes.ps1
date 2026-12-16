[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^emulator-[0-9]+$')][string]$Serial,
    [ValidateSet('All','frames','network','cancellation','process','missingSource','liveUpload')][string]$Case = 'All',
    [string]$Adb = 'adb',
    [string]$Python = 'python',
    [switch]$Install
)
# PowerShell 7. Tests only run on a throwaway AVD. Never change the host network.
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
if ((& $Adb -s $Serial emu avd name) -notcontains 'bq-fluxio') { throw 'Disposable bq-fluxio AVD required' }
if ((& $Adb -s $Serial shell getprop sys.boot_completed) -ne '1') { throw 'Android boot has not completed' }
$dir = Join-Path $repo 'bq-results'
New-Item -Path $dir -ItemType Directory -Force | Out-Null
$tag = [guid]::NewGuid().ToString('N').Substring(0,8)
$runner = 'com.example.fluxio.optimized.test/androidx.test.runner.AndroidJUnitRunner'
$fixture = $null
$trace = $null
$headers = @{
    LIVE = 'block,position,preset,runId,confirmedBytes,durationMs,cpuMs,prepareMs,stagedBytes,peakWorkers,acceptedBeforeSecondSign,publications,progressWrites,frames,overDeadline,p50Us,p95Us,droppedReports'
    M3 = 'index,stage,preset,durationMs,publications,frames,overDeadline,p50Us,p95Us,droppedReports'
    M5 = 'index,preset,attempts,attemptsOffline,retries,waitedForNetwork,onlineMs,completedMs,afterOnlineMs'
    M6 = 'index,preset,cancelToJoinUs,cancelToEofObservedUs,callCancelled'
    RESTART = 'previousPid,currentPid,uploadedBytes,confirmedBytes,cacheBefore,cacheAfter'
    SOURCE = 'errorType,pending'
}
function Invoke-DeviceProbe([string]$Method, [string]$Metric, [int]$Count) {
    Write-Host "Starting $Method"
    $command = @('shell','am','instrument','-w','-e','class',"com.example.fluxio.DeviceProbeTest#$Method",'-e','bq_probe','isolated')
    if ($Method -eq 'processStart') { $command += @('-e','bq_kill','after_two_acks') }
    $output = & $Adb -s $Serial @command $runner
    if ($Method -eq 'processStart' -and ($output -match 'Process crashed|Process died|INSTRUMENTATION_ABORTED')) {
        Write-Host 'Test process stopped. Checking durable state in a fresh process.'
        return
    }
    $data = @($output | Where-Object { $_ -match "^BQ_$Metric," } | ForEach-Object { $_.Trim() -replace "^BQ_$Metric,",'' })
    if ($LASTEXITCODE -ne 0 -or !($output -match 'OK \(1 test\)') -or $data.Count -ne $Count) {
        $output | Select-Object -First 24 | Write-Host
        throw "Probe failed: $Method"
    }
    $path = Join-Path $dir "bq-$Metric-$tag.csv"
    @($headers[$Metric]) + $data | Set-Content -LiteralPath $path -Encoding utf8
    Write-Host "$path ($Count records)"
    if ($Metric -eq 'LIVE') {
        & $Python -B -X utf8 (Join-Path $PSScriptRoot 'measure_live.py') $path
        if ($LASTEXITCODE -ne 0) { throw 'Live upload CSV validation failed' }
    }
}
try {
    if ($Install) {
        $apk = Join-Path $repo 'Fluxio-Android/app/build/outputs/apk'
        foreach ($file in @("$apk/optimized/benchmark/app-optimized-benchmark.apk",
                            "$apk/androidTest/optimized/benchmark/app-optimized-benchmark-androidTest.apk")) {
            & $Adb -s $Serial install -r -t $file
            if ($LASTEXITCODE -ne 0) { throw "Install failed" }
        }
    }
    if ($Case -in 'All','process','network','missingSource','liveUpload') {
        if (Get-NetTCPConnection -State Listen -LocalPort 18081 -ErrorAction SilentlyContinue) { throw 'Test port in use' }
        $file = Join-Path $PSScriptRoot 'bq_device_fixture.py'
        $fixtureError = Join-Path $env:TEMP "bq-fixture-$tag.log"
        $fixture = Start-Process -WindowStyle Hidden -FilePath $Python -ArgumentList @('-B',('"' + $file + '"')) -RedirectStandardError $fixtureError -PassThru
        for ($i=0; $i -lt 30; $i++) {
            Start-Sleep -Milliseconds 500
            if ($fixture.HasExited) { throw 'Fixture failed to start' }
            try {
                $resp = Invoke-WebRequest -Method Put -Uri http://127.0.0.1:18081/probe -Body ([byte[]]::new(65536)) -TimeoutSec 3
                if ($resp.StatusCode -eq 200) { break }
            } catch { if ($i -eq 29) { throw } }
        }
    }
    if ($Case -in 'All','liveUpload') {
        & $Adb -s $Serial shell input keyevent KEYCODE_WAKEUP
        & $Adb -s $Serial shell wm dismiss-keyguard
        Invoke-DeviceProbe liveUpload LIVE 22
    }
    if ($Case -in 'All','cancellation') { Invoke-DeviceProbe cancellation M6 8 }
    if ($Case -in 'All','frames') {
        & $Adb -s $Serial shell input keyevent KEYCODE_WAKEUP
        & $Adb -s $Serial shell wm dismiss-keyguard
        $trace = "/data/misc/perfetto-traces/bq-$tag.perfetto-trace"
        $config = @'
buffers { size_kb: 12288 fill_policy: RING_BUFFER }
data_sources { config { name: "linux.ftrace" ftrace_config {
  ftrace_events: "ftrace/print" atrace_categories: "gfx" atrace_categories: "view"
  atrace_apps: "com.example.fluxio.optimized"
} } }
data_sources { config { name: "android.surfaceflinger.frametimeline" } }
duration_ms: 80000
'@
        ($config -replace "`r","") | & $Adb -s $Serial shell perfetto --txt -c - --background -o $trace
        if ($LASTEXITCODE -ne 0) { throw 'Failed to start Perfetto' }
        $deadline = (Get-Date).AddSeconds(83)
        Invoke-DeviceProbe frames M3 10
    }
    if ($Case -in 'All','process') {
        Invoke-DeviceProbe processStart NONE 0
        Invoke-DeviceProbe processResume RESTART 1
    }
    if ($Case -in 'All','missingSource') { Invoke-DeviceProbe missingSource SOURCE 1 }
    if ($Case -in 'All','network') {
        if ((& $Adb -s $Serial shell cmd connectivity airplane-mode) -ne 'disabled') { throw 'Unexpected initial network state' }
        try { Invoke-DeviceProbe network M5 4 }
        finally { & $Adb -s $Serial shell cmd connectivity airplane-mode disable }
    }
    if ($trace) {
        while ((Get-Date) -lt $deadline) { Start-Sleep -Seconds 1 }
        $local = Join-Path $dir "bq-M3-$tag.perfetto-trace"
        & $Adb -s $Serial pull $trace $local
        if ($LASTEXITCODE -ne 0 -or (Get-Item -LiteralPath $local).Length -eq 0) { throw 'Missing trace' }
    }
} finally {
    if ($fixture -and !$fixture.HasExited) { Stop-Process -InputObject $fixture -Force }
    if ($fixtureError -and (Test-Path -LiteralPath $fixtureError)) {
        if ($fixture) { $fixture.WaitForExit() }
        Get-Content -LiteralPath $fixtureError -Tail 12 | Write-Host
        Remove-Item -LiteralPath $fixtureError -Force
    }
}
