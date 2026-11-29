param([string]$Container = 'fluxio-e2e-minio-1')

$ErrorActionPreference = 'Stop'
$output = Join-Path (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path 'benchmark-logs'
New-Item -ItemType Directory -Force -Path $output | Out-Null
$file = Join-Path $output 'minio-upload-trace.csv'
if (-not (Test-Path $file) -or (Get-Item $file).Length -eq 0) {
    'timestamp,api,uploadId,partNumber,requestBytes,statusCode,serverDurationMillis,timeToFirstByteMillis' |
        Set-Content -Path $file
}

Write-Output "Capturing MinIO PUT requests to $file. Run the Android upload, then press Ctrl+C."
& docker exec $Container mc admin trace --json --disable-pager --method PUT local |
    ForEach-Object {
        try {
            $entry = $_ | ConvertFrom-Json
            if ($entry.api -notin @('s3.PutObjectPart', 's3.PutObject')) { return }
            $queryText = [string]$entry.query
            $uploadId = [uri]::UnescapeDataString([regex]::Match($queryText, '(?:^|&)uploadId=([^&]*)').Groups[1].Value)
            $partNumber = [regex]::Match($queryText, '(?:^|&)partNumber=(\d+)').Groups[1].Value
            $values = @(
                [string]$entry.time,
                [string]$entry.api,
                $uploadId,
                $partNumber,
                [string]$entry.callStats.rx,
                [string]$entry.statusCode,
                ([double]$entry.callStats.duration / 1e6).ToString('F3', [cultureinfo]::InvariantCulture),
                ([double]$entry.callStats.timeToFirstByte / 1e6).ToString('F3', [cultureinfo]::InvariantCulture)
            )
            ($values -join ',') | Add-Content -Path $file
        } catch {
            Write-Warning "Skipped an unrecognized MinIO trace event: $($_.Exception.Message)"
        }
    }
