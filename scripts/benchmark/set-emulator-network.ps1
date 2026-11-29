param(
    [ValidateSet('Ethernet', 'WiFi')][string]$Mode = 'Ethernet',
    [string]$Adb = 'C:\Users\hoang\AppData\Local\Android\Sdk\platform-tools\adb.exe',
    [string]$Device = 'emulator-5554'
)

$ErrorActionPreference = 'Stop'
$action = if ($Mode -eq 'Ethernet') { 'disable' } else { 'enable' }
& $Adb -s $Device shell svc wifi $action
if ($LASTEXITCODE -ne 0) { throw "Could not change emulator Wi-Fi state" }

$expected = if ($Mode -eq 'Ethernet') { 'eth0' } else { 'wlan0' }
for ($attempt = 0; $attempt -lt 10; $attempt++) {
    Start-Sleep -Seconds 1
    $route = (& $Adb -s $Device shell ip route get 10.0.2.2) -join ' '
    if ($LASTEXITCODE -ne 0) { throw 'Could not read emulator route' }
    if ($route -match "\bdev $expected\b") {
        Write-Output "$Mode active: $route"
        exit 0
    }
}
throw "Emulator did not switch to $Mode. Last route: $route"
