# Analyze only paired, successful, fresh uploads. Individual cold runs and faults stay in the CSV.
[CmdletBinding()]
param([Parameter(Mandatory)][string]$Path)
$ErrorActionPreference = 'Stop'
$rows = @(Import-Csv -LiteralPath $Path)
$paired = @($rows | Where-Object stage -eq 'paired')
if ($paired.Count -lt 4 -or $paired.Count % 2 -ne 0) { throw 'Need at least two complete pairs.' }
if (@($paired.sha256Base64 | Sort-Object -Unique).Count -ne 1 -or
    @($paired.bytes | Sort-Object -Unique).Count -ne 1 -or
    @($paired.runId | Sort-Object -Unique).Count -ne $paired.Count) { throw 'Unmatched inputs or duplicate run.' }
foreach ($row in $paired) {
    if (!$row.sha256Base64 -or !$row.runId -or [long]$row.bytes -le 0 -or
        [long]$row.durationMs -le 0 -or [long]$row.confirmedBytes -ne [long]$row.bytes -or
        [long]$row.attemptedBytes -ne [long]$row.bytes -or [int]$row.retries -ne 0) {
        throw 'An interrupted, invalid or resumed transfer cannot enter the paired comparison.'
    }
}
function Get-PilotMedian([double[]]$Values) {
    $sorted = @($Values | Sort-Object)
    $n = $sorted.Count
    ($sorted[[int][math]::Floor(($n - 1) / 2)] + $sorted[[int][math]::Floor($n / 2)]) / 2
}
$pairs = for ($i = 0; $i -lt $paired.Count; $i += 2) {
    $pair = @($paired[$i],$paired[$i+1])
    $a = @($pair | Where-Object { $_.flavor -eq 'normal' -and $_.preset -eq 'REFERENCE' })
    $b = @($pair | Where-Object { $_.flavor -eq 'optimized' -and $_.preset -eq 'FULL' })
    if ($a.Count -ne 1 -or $b.Count -ne 1) { throw "Invalid pair starting at $i" }
    [pscustomobject]@{ Normal = $a[0]; Optimized = $b[0] }
}
foreach ($field in 'durationMs','cpuMs','peakHeapBytes','stagedBytes','publications','progressWrites','peakWorkers') {
    $a = @($pairs | ForEach-Object { [double]$_.Normal.$field })
    $b = @($pairs | ForEach-Object { [double]$_.Optimized.$field })
    $diff = for ($i = 0; $i -lt $pairs.Count; $i++) { $b[$i] - $a[$i] }
    [pscustomobject]@{
        Metric = $field
        Pairs = $pairs.Count
        NormalMedian = Get-PilotMedian $a
        OptimizedMedian = Get-PilotMedian $b
        MedianPairedDifference = Get-PilotMedian $diff
        NormalMin = ($a | Measure-Object -Minimum).Minimum
        NormalMax = ($a | Measure-Object -Maximum).Maximum
        OptimizedMin = ($b | Measure-Object -Minimum).Minimum
        OptimizedMax = ($b | Measure-Object -Maximum).Maximum
    }
}
