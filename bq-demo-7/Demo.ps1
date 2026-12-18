param([string]$Serial, [switch]$Install)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$python = Get-Command python.exe -ErrorAction SilentlyContinue
if (!$python) { $python = Get-Command py.exe -ErrorAction SilentlyContinue }
if (!$python) { throw 'Python 3 is required.' }
if ($Install) {
    $adb = (Get-Command adb.exe -ErrorAction SilentlyContinue).Source
    if (!$adb) { $adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" }
    if (!(Test-Path -LiteralPath $adb)) { throw 'Install Android SDK platform-tools first.' }
    $devices = @(& $adb devices | ForEach-Object { if ($_ -match '^(emulator-\d+)\s+device$') { $Matches[1] } })
    if (!$Serial -and $devices.Count -eq 1) { $Serial = $devices[0] }
    if (!$Serial -or $Serial -notin $devices) { throw 'Start an Android emulator or specify -Serial emulator-5554.' }
    if ((& $adb -s $Serial shell getprop sys.boot_completed) -ne '1') { throw 'Please wait for Android to start.' }
    foreach ($name in 'Normal','Optimized') {
        $file = Join-Path $PSScriptRoot "Fluxio-$name.apk"
        $msg = & $adb -s $Serial install -r $file
        if ($LASTEXITCODE -ne 0 -or $msg -notcontains 'Success') { throw "Install failed for $name. $msg" }
        Write-Host "Installed Fluxio $name on $Serial"
    }
}
Write-Host 'Keep this window open while using the Android lab. Ctrl+C to exit.'
& $python.Source -B .\bq_device_fixture.py
