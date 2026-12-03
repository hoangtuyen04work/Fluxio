$ErrorActionPreference='Stop'
$taskRoot='D:\KMA\Fluxio\.artifact-update-20261204'
$word=$null
$report=$null
try {
    Write-Output 'Creating isolated Word instance'
    $word=New-Object -ComObject Word.Application
    $word.Visible=$true
    $word.DisplayAlerts=0
    Write-Output 'Opening staged report read-only'
    $report=$word.Documents.Open((Join-Path $taskRoot 'updated-report.docx'),$false,$true)
    Write-Output 'Exporting PDF'
    $report.SaveAs2((Join-Path $taskRoot 'updated-report.pdf'),17)
    Write-Output 'PDF exported'
} finally {
    if($null -ne $report){$report.Close(0);[void][System.Runtime.InteropServices.Marshal]::ReleaseComObject($report)}
    if($null -ne $word){$word.Quit();[void][System.Runtime.InteropServices.Marshal]::ReleaseComObject($word)}
}
