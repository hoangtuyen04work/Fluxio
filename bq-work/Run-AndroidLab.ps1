[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^emulator-[0-9]+$')][string]$Serial,
    [ValidateSet('suite','normal','optimized','resume','two','pair','reverse')][string]$Case='suite',
    [ValidateSet(10,36,100,500,1024)][int]$SizeMiB=36,
    [switch]$CleanUpload,
    [switch]$Install,
    [string]$Adb='adb',
    [string]$Python='python'
)
$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
if ((& $Adb -s $Serial emu avd name) -notcontains 'bq-fluxio') { throw 'Use the disposable bq-fluxio AVD' }
if ((& $Adb -s $Serial shell getprop sys.boot_completed) -ne '1') { throw 'Wait for boot completion' }
if (Get-NetTCPConnection -State Listen -LocalPort 18081 -ErrorAction SilentlyContinue) { throw 'Test port already in use' }
$tag=[guid]::NewGuid().ToString('N').Substring(0,8)
$results=Join-Path $repo "bq-results/bq-lab-$tag"
$fixture=$null
$cases=switch ($Case) {
    'suite' { 'optimized','resume','two','normal' }
    'pair' { 'normal','optimized' }
    'reverse' { 'optimized','normal' }
    default { $Case }
}
try {
    $apk=Join-Path $repo 'Fluxio-Android/app/build/outputs/apk'
    foreach ($flavor in 'optimized','normal') {
        if (($flavor -eq 'normal' -and $cases -notcontains 'normal') -or
            ($flavor -eq 'optimized' -and $Case -eq 'normal')) { continue }
        if ($Install) {
            foreach ($file in "$apk/$flavor/benchmark/app-$flavor-benchmark.apk",
                "$apk/androidTest/$flavor/benchmark/app-$flavor-benchmark-androidTest.apk") {
                & $Adb -s $Serial install -r -t $file
                if ($LASTEXITCODE -ne 0) { throw "Cannot install $file" }
            }
        }
        if ($flavor -eq 'optimized') {
            & $Adb -s $Serial shell pm grant com.example.fluxio.optimized android.permission.POST_NOTIFICATIONS
            if ($LASTEXITCODE -ne 0) { throw 'Notification permission failed' }
        }
    }
    & $Adb -s $Serial shell input keyevent KEYCODE_WAKEUP
    & $Adb -s $Serial shell wm dismiss-keyguard
    & $Adb -s $Serial shell settings put system screen_off_timeout 3600000
    $file=Join-Path $PSScriptRoot 'bq_device_fixture.py'
    $fixture=Start-Process -FilePath $Python -ArgumentList @('-B',('"' + $file + '"')) -WindowStyle Hidden -PassThru
    for($i=0; $i -lt 40; $i++) {
        Start-Sleep -Milliseconds 500
        if ($fixture.HasExited) {throw 'HTTP fixture stopped'}
        try {
            $ping=Invoke-WebRequest -Method Put -Uri http://127.0.0.1:18081/probe -Body ([byte[]]::new(65536)) -TimeoutSec 2
            if ($ping.StatusCode -eq 200) {break}
        } catch {if ($i -eq 39) { throw }}
    }
    foreach ($name in $cases) {
        $flavor=if ($name -eq 'normal') {'normal'} else {'optimized'}
        $pkg="com.example.fluxio.$flavor"
        $preset=switch ($name) { 'normal' {'REFERENCE'} 'two' {'TWO_WORKERS'} default {'FULL'} }
        $scenario=if ($CleanUpload -and $name -ne 'resume') {'clean'} else {$name}
        Write-Host "Testing $name / $preset / $SizeMiB MiB / $scenario"
        $log=& $Adb -s $Serial shell am instrument -w -e class com.example.fluxio.ExperimentScreenTest -e bq_lab isolated -e bq_case $scenario -e bq_size $SizeMiB -e bq_preset $preset "$pkg.test/androidx.test.runner.AndroidJUnitRunner"
        if ($LASTEXITCODE -ne 0 -or !($log -match 'OK \(1 test\)') -or !($log -match '^BQ_LAB,')) {
            $log | Select-Object -First 26 | Write-Host
            New-Item -Path $results -ItemType Directory -Force | Out-Null
            & $Adb -s $Serial shell screencap -p /sdcard/bq-fail.png
            & $Adb -s $Serial pull /sdcard/bq-fail.png "$results/$name-fail.png"
            throw "Lab test failed for $name"
        }
        New-Item -Path $results -ItemType Directory -Force | Out-Null
        $files=@('lab.csv','controls.png','running.png','result.png')
        if ($name -eq 'resume') { $files += 'paused.png' }
        foreach ($item in $files) {
            & $Adb -s $Serial pull "/sdcard/Android/data/$pkg/files/bq-$item" "$results/$name-$item" | Out-Null
            if ($LASTEXITCODE -ne 0) { throw "Missing $item" }
        }
        $log | Where-Object { $_ -match '^BQ_LAB,' } | Write-Host
        Write-Host $results
    }
} finally {
    if ($fixture -and !$fixture.HasExited) { Stop-Process -InputObject $fixture -Force }
}
