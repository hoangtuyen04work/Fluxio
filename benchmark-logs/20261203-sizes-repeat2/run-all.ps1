$ErrorActionPreference = 'Stop'
$existing = Join-Path $PSScriptRoot 'run-catalog.csv'
$completed = @()
if (Test-Path -LiteralPath $existing) {
    $recorded = @(Import-Csv -LiteralPath $existing)
    $results = @(Import-Csv -LiteralPath (Join-Path $PSScriptRoot 'run-results.csv'))
    foreach ($entry in $recorded) {
        $match = @($results | Where-Object { $_.runId -eq $entry.runId -and $_.status -eq 'SUCCESS' })
        if ($match.Count -ne 1) { throw 'Previously started upload lacks a successful result; do not duplicate it' }
        $completed += $entry
    }
}
$order = 0
foreach ($sizeMiB in @(10,50,100,500)) {
    foreach ($case in @(@{mode='NORMAL';repeat=1},@{mode='OPTIMIZED';repeat=1},@{mode='OPTIMIZED';repeat=2},@{mode='NORMAL';repeat=2})) {
        $order++
        $done = @($completed | Where-Object { [int]$_.sampleOrder -eq $order })
        if ($done.Count -gt 0) {
            if ($done.Count -ne 1 -or $done[0].mode -ne $case.mode -or [int]$done[0].sizeMiB -ne $sizeMiB -or [int]$done[0].repeat -ne $case.repeat) { throw 'Recorded run differs from the planned measurement' }
            Write-Output "SKIP_ALREADY_MEASURED sample=$order/16"
            continue
        }
        & powershell.exe -NoProfile -File (Join-Path $PSScriptRoot 'run-one.ps1') -Mode $case.mode -SizeMiB $sizeMiB -Repeat $case.repeat -SampleOrder $order
        if ($LASTEXITCODE -ne 0) { throw "Measured sample $order failed; no automatic extra upload will be started" }
        Start-Sleep -Seconds 2
    }
    Write-Output "SIZE_COMPLETE sizeMiB=$sizeMiB measuredRuns=4"
}
Write-Output 'ALL_16_MEASUREMENTS_COMPLETE'
