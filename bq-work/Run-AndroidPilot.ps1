# PowerShell 7. Use only a disposable AVD with the matching benchmark builds.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^emulator-[0-9]+$')][string]$Serial,
    [ValidateSet('Smoke','Pairs','Study','Resume')][string]$Suite = 'Smoke',
    [string]$Java = 'java',
    [string]$Adb = 'adb',
    [switch]$ReuseInstalled
)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$apk = Join-Path $repo 'Fluxio-Android/app/build/outputs/apk'
$jar = (Get-Item -LiteralPath (Join-Path $repo 'fluxio/target/fluxio-0.0.1-SNAPSHOT.jar')).FullName
if ((& $Adb -s $Serial emu avd name) -notcontains 'bq-fluxio') { throw 'Use the isolated bq-fluxio AVD.' }
if ((& $Adb -s $Serial shell getprop sys.boot_completed) -ne '1') { throw 'Wait for Android to boot.' }
if (Get-NetTCPConnection -State Listen | Where-Object { $_.LocalPort -in 15432,18080,19000 }) {
    throw 'Another process is using a pilot port.'
}
if ((& $Adb -s $Serial reverse --list) -match 'tcp:(18080|19000)\b') { throw 'ADB port already forwarded.' }
$id = [guid]::NewGuid().ToString('N').Substring(0,8)
$resultDir = Join-Path $repo 'bq-results'
New-Item -Path $resultDir -ItemType Directory -Force | Out-Null
$result = Join-Path $resultDir "bq-$Suite-$id.csv"
$pg = "bq-pg-$id"
$store = "bq-minio-$id"
$containers = @()
$forwarded = @()
$backend = $null
$savedVars = @{}
function Set-PilotVariable([string]$Name, [string]$Value) {
    $savedVars[$Name] = [Environment]::GetEnvironmentVariable($Name,'Process')
    [Environment]::SetEnvironmentVariable($Name,$Value,'Process')
}
function Wait-PilotHttp([string]$Url) {
    for ($i=0; $i -lt 100; $i++) {
        if ($backend -and $backend.HasExited) { throw 'Spring Boot exited before it became ready.' }
        try {
            $response = Invoke-WebRequest -Uri $Url -SkipHttpErrorCheck -TimeoutSec 3
            if ($response.StatusCode -in 200,401,403,404,405) { return }
        } catch [System.Net.Http.HttpRequestException] { }
          catch [System.Threading.Tasks.TaskCanceledException] { }
        Start-Sleep -Seconds 2
    }
    throw "Service unavailable at $Url"
}
function Invoke-PilotCase([string]$Variant, [string]$Preset, [string]$Stage) {
    Write-Host "Running $Stage $Variant $Preset"
    $package = "com.example.fluxio.$Variant.test/androidx.test.runner.AndroidJUnitRunner"
    $output = & $Adb -s $Serial shell am instrument -w -e class com.example.fluxio.RealStackTest -e bq_real 1 -e bq_session $env:FLUXIO_PASSWORD -e bq_preset $Preset $package
    $line = @($output | Where-Object { $_ -match '^BQ_RESULT,' })
    if ($LASTEXITCODE -ne 0 -or $line.Count -ne 1 -or !($output -match 'OK \(1 test\)')) {
        $output | Where-Object { $_ -match 'Exception|Error|at com.example.fluxio|^FAILURES' } |
            ForEach-Object { ($_ -replace 'https?://\S+','[url]') -replace $env:FLUXIO_PASSWORD,'[hidden]' } |
            Select-Object -First 12 | Write-Host
        throw "Failed $Variant $Preset. Prior successful rows remain in $result."
    }
    $row = $line[0].Trim().Substring(10)
    if ($row.Split(',').Count -ne 17) { throw 'Unexpected pilot result.' }
    Add-Content -LiteralPath $result -Value "$Stage,$row" -Encoding utf8
    Write-Host "$Stage,$row"
}
try {
    foreach ($flavor in 'normal','optimized') {
        foreach ($file in @("$apk/$flavor/benchmark/app-$flavor-benchmark.apk",
                            "$apk/androidTest/$flavor/benchmark/app-$flavor-benchmark-androidTest.apk")) {
            if ($ReuseInstalled) {
                $app = "com.example.fluxio.$flavor"
                if ($file -match '-androidTest[.]apk$') { $app += '.test' }
                $location = (& $Adb -s $Serial shell pm path $app) -replace '^package:',''
                if ($location -match '^/data/app/[a-zA-Z0-9./~_=-]+/base[.]apk$') {
                    $hash = (& $Adb -s $Serial shell sha256sum $location) -split '\s+' | Select-Object -First 1
                    if ($hash -eq (Get-FileHash -LiteralPath $file).Hash) { continue }
                }
            }
            $installed = & $Adb -s $Serial install -r -t $file
            if ($LASTEXITCODE -ne 0 -or $installed -notcontains 'Success') { throw "Cannot install $file" }
        }
    }
    Set-PilotVariable POSTGRES_USER 'bqtest'
    Set-PilotVariable POSTGRES_DB 'bqtest'
    Set-PilotVariable POSTGRES_PASSWORD ([guid]::NewGuid().ToString('N'))
    Set-PilotVariable MINIO_ROOT_USER 'bqtest'
    Set-PilotVariable MINIO_ROOT_PASSWORD ([guid]::NewGuid().ToString('N'))
    $pgId = docker run -d --rm --name $pg --pull never -p 127.0.0.1:15432:5432 -e POSTGRES_DB -e POSTGRES_USER -e POSTGRES_PASSWORD fluxio-e2e-postgres:17 -c shared_buffers=32MB
    if ($LASTEXITCODE -ne 0) { throw 'Failed to start isolated PostgreSQL.' }
    $containers += $pgId
    $storeId = docker run -d --rm --name $store --pull never -p 127.0.0.1:19000:9000 -e MINIO_ROOT_USER -e MINIO_ROOT_PASSWORD -e GOMEMLIMIT=256MiB fluxio-e2e-minio:2025.5.24
    if ($LASTEXITCODE -ne 0) { throw 'Failed to start isolated MinIO.' }
    $containers += $storeId
    Write-Host "Waiting for isolated storage"
    Wait-PilotHttp 'http://127.0.0.1:19000/minio/health/ready'
    docker exec $store /bin/bash -ec 'for i in {1..60}; do if mc alias set local http://127.0.0.1:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" >/dev/null 2>&1 && mc mb --ignore-existing local/bqtest; then exit 0; fi; sleep 2; done; exit 1'
    if ($LASTEXITCODE -ne 0) { throw 'MinIO bucket setup failed.' }
    for ($i=0; $i -lt 40; $i++) {
        docker exec $pg pg_isready -U bqtest -d bqtest -h 127.0.0.1 | Out-Null
        if ($LASTEXITCODE -eq 0) { break }
        Start-Sleep -Seconds 1
    }
    if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL not ready.' }
    Set-PilotVariable FLUXIO_DB_PORT '15432'
    Set-PilotVariable FLUXIO_DB_NAME 'bqtest'
    Set-PilotVariable FLUXIO_DB_USER 'bqtest'
    Set-PilotVariable FLUXIO_DB_PASSWORD $env:POSTGRES_PASSWORD
    Set-PilotVariable FLUXIO_STORAGE_PORT '19000'
    Set-PilotVariable FLUXIO_STORAGE_PUBLIC_ENDPOINT 'http://127.0.0.1:19000'
    Set-PilotVariable FLUXIO_STORAGE_BUCKET 'bqtest'
    Set-PilotVariable FLUXIO_STORAGE_ACCESS_KEY $env:MINIO_ROOT_USER
    Set-PilotVariable FLUXIO_STORAGE_SECRET_KEY $env:MINIO_ROOT_PASSWORD
    Set-PilotVariable FLUXIO_USERNAME 'bqtest'
    Set-PilotVariable FLUXIO_PASSWORD ([guid]::NewGuid().ToString('N'))
    Set-PilotVariable FLUXIO_BACKEND_PORT '18080'
    $backend = Start-Process -WindowStyle Hidden -FilePath $Java -PassThru -ArgumentList @(
        '-Xmx256m','-XX:ActiveProcessorCount=2','-XX:TieredStopAtLevel=1','-jar',('"' + $jar + '"'),
        '--spring.profiles.active=e2e','--server.address=127.0.0.1','--spring.datasource.hikari.maximum-pool-size=3')
    Write-Host "Waiting for isolated backend"
    Wait-PilotHttp 'http://127.0.0.1:18080/api/v1/auth/login'
    foreach ($port in '18080','19000') {
        & $Adb -s $Serial reverse "tcp:$port" "tcp:$port"
        if ($LASTEXITCODE -ne 0) { throw "Reverse failed on $port" }
        $forwarded += $port
    }
    Set-Content -LiteralPath $result -Encoding utf8 -Value 'stage,flavor,preset,runId,bytes,sha256Base64,durationMs,cpuMs,peakHeapBytes,uidTxBytes,stagedBytes,attemptedBytes,confirmedBytes,publications,progressWrites,retries,peakWorkers,partPuts'
    if ($Suite -ne 'Resume') {
        Invoke-PilotCase normal REFERENCE warmup
        Invoke-PilotCase optimized FULL warmup
    }
    if ($Suite -in 'Pairs','Study') {
        foreach ($pair in 'AB','BA','AB','BA') {
            foreach ($entry in $pair.ToCharArray()) {
                if ($entry -eq 'A') { Invoke-PilotCase normal REFERENCE paired }
                else { Invoke-PilotCase optimized FULL paired }
            }
        }
    }
    if ($Suite -eq 'Study') {
        foreach ($preset in 'REFERENCE','NO_M1','NO_M2','FULL','NO_M3','NO_M4','NO_M5','NO_M6','FULL') {
            Invoke-PilotCase optimized $preset ablation
        }
    }
    if ($Suite -ne 'Pairs') { Invoke-PilotCase optimized RESUME recovery }
    Write-Host "Saved $result"
} finally {
    foreach ($port in $forwarded) { & $Adb -s $Serial reverse --remove "tcp:$port" }
    if ($backend -and !$backend.HasExited) { Stop-Process -InputObject $backend -Force }
    foreach ($container in $containers) {
        if ($container -match '^[a-f0-9]{64}$') { docker stop -t 5 $container | Out-Null }
    }
    foreach ($name in $savedVars.Keys) { [Environment]::SetEnvironmentVariable($name,$savedVars[$name],'Process') }
}
