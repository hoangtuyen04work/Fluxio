[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Serial,
    [ValidateSet('Collect','Measure')][string]$Action='Measure',
    [ValidateRange(1,100)][int]$Iterations=10,
    [switch]$Reverse,
    [string]$Adb='adb'
)
$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/..").Path
if ($Adb -eq "adb" -and !(Get-Command adb.exe -ErrorAction SilentlyContinue)) { $Adb="$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" }
$app="$root/Fluxio-Optimized.apk"
$test="$PSScriptRoot/macrobenchmark-benchmark.apk"
$bench='com.example.fluxio.macrobenchmark'
$runner="$bench/androidx.test.runner.AndroidJUnitRunner"
function Invoke-Device {
    $lines = & $Adb -s $Serial @args
    if ($LASTEXITCODE) { throw "ADB failed: $lines" }
    $lines
}
if ([int](Invoke-Device shell getprop ro.build.version.sdk) -lt 34) { throw 'Requires Android 14+' }
$emulator=(Invoke-Device shell getprop ro.kernel.qemu) -eq '1'
$extra=@()
if ($emulator) { $extra=@('-e','androidx.benchmark.suppressErrors','EMULATOR') }
$tag=[guid]::NewGuid().ToString('N').Substring(0,8)
$out=(New-Item -ItemType Directory "$root/bq-results/bq-art-$tag").FullName
Write-Host $out
foreach ($apk in $app,$test) {
    if ((Invoke-Device install -r -t $apk) -notcontains 'Success') { throw "Install failed: $apk" }
}
$cases=if ($Action -eq 'Collect') { 'FluxioProfile' }
    elseif ($Reverse) { 'FluxioBenchmark#labNone','FluxioBenchmark#labProfile','FluxioBenchmark#coldProfile','FluxioBenchmark#coldNone' }
    else { 'FluxioBenchmark#labProfile','FluxioBenchmark#labNone','FluxioBenchmark#coldNone','FluxioBenchmark#coldProfile' }
@{
    apkSha256=(Get-FileHash $app).Hash
    testSha256=(Get-FileHash $test).Hash
    emulator=$emulator
    sdk=(Invoke-Device shell getprop ro.build.version.sdk)
    model=(Invoke-Device shell getprop ro.product.model)
    order=$cases
    iterations=$Iterations
} | ConvertTo-Json | Set-Content "$out/device.json"
$remote="/sdcard/Android/media/$bench"
foreach ($case in $cases) {
    Write-Host $case
    for ($attempt=1; $attempt -le 3; $attempt++) {
        $log=Invoke-Device shell am instrument -w @extra -e iterations $Iterations -e class "$bench.$case" $runner
        if (-not $emulator -or $attempt -eq 3 -or
            -not ($log -match 'Failed to stop .*processName=perfetto')) { break }
        # Discard the entire failed case. Never combine samples across retries.
        $log | Set-Content "$out/$case.failed-$attempt.log"
        Start-Sleep -Seconds 8
    }
    $log | Set-Content "$out/$case.log"
    if (-not ($log -match '^OK \(1 test\)')) { throw "Instrumentation failed: $log" }
    if ($Action -eq 'Collect') {
        $file="$out/baseline-prof.txt"
        Invoke-Device pull "$remote/FluxioProfile_collect-baseline-prof.txt" $file | Out-Null
        foreach ($symbol in 'MainActivity;->onCreate(', 'TransferViewModel;->enterLab(', 'ExperimentScreenKt;->ExperimentControls(') {
            if (-not (Select-String -SimpleMatch $symbol -Path $file -Quiet)) { throw "Missing $symbol" }
        }
        Write-Host "Review $file before copying it to app/src/optimizedBenchmark/art and rebuilding."
    }
    if ($Action -eq 'Measure') {
        $metric=if ($case -like '*#cold*') { 'timeToInitialDisplayMs' } else { 'FluxioLabReadyFirstMs' }
        $json="$out/$case.json"
        Invoke-Device pull "$remote/$bench-benchmarkData.json" $json | Out-Null
        $items=(Get-Content $json -Raw | ConvertFrom-Json).benchmarks
        $item=@($items | Where-Object { $_.name -eq $case.Split('#')[1] })
        if ($item.Count -ne 1) { throw "Unexpected benchmark name: $case" }
        $data=$item[0].metrics.$metric
        if ($data.runs.Count -ne $Iterations -or @($data.runs | Where-Object { $_ -le 0 }).Count) {
            throw "Missing or invalid samples: $metric"
        }
        Write-Host "$metric median $($data.median) ms"
    }
}

