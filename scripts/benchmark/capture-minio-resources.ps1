param([string]$Container = 'fluxio-e2e-minio-1')

$ErrorActionPreference = 'Stop'
$output = Join-Path (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path 'benchmark-logs'
New-Item -ItemType Directory -Force -Path $output | Out-Null
$file = Join-Path $output 'minio-resources.csv'
if (-not (Test-Path $file) -or (Get-Item $file).Length -eq 0) {
    'timestamp,cpuPercent,memoryUsage,networkIO,blockIO' | Set-Content -Path $file
}
Write-Output "Sampling MinIO resources to $file. Run the Android upload, then press Ctrl+C."
while ($true) {
    $sample = & docker stats --no-stream --format '{{.CPUPerc}}|{{.MemUsage}}|{{.NetIO}}|{{.BlockIO}}' $Container
    if ($LASTEXITCODE -ne 0) { throw 'Could not sample MinIO container' }
    $values = ([string]$sample).Split('|')
    if ($values.Count -eq 4) {
        [System.IO.File]::AppendAllText($file,
            ((Get-Date).ToUniversalTime().ToString('o') + ',' + ($values -join ',') + "`n"))
    }
    Start-Sleep -Seconds 2
}
