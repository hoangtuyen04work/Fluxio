$ErrorActionPreference='Stop'
$taskRoot='D:\KMA\Fluxio\.artifact-update-20261204'
$word=$null
$report=$null
try {
    $word=New-Object -ComObject Word.Application
    $word.Visible=$false
    $word.DisplayAlerts=0
    $report=$word.Documents.Open((Join-Path $taskRoot 'updated-report.docx'),$false,$false)
    $report.Repaginate()
    $null=$report.Fields.Update()
    foreach($toc in $report.TablesOfContents){$toc.Update()}
    foreach($toc in $report.TablesOfFigures){$toc.Update()}
    $report.Repaginate()
    foreach($toc in $report.TablesOfContents){$toc.UpdatePageNumbers()}
    $report.Save()
    $report.ExportAsFixedFormat((Join-Path $taskRoot 'updated-report.pdf'),17)
    [pscustomobject]@{Pages=$report.ComputeStatistics(2);Pdf=(Join-Path $taskRoot 'updated-report.pdf')} | ConvertTo-Json
} finally {
    if($null -ne $report){$report.Close(0);[void][System.Runtime.InteropServices.Marshal]::ReleaseComObject($report)}
    if($null -ne $word){$word.Quit();[void][System.Runtime.InteropServices.Marshal]::ReleaseComObject($word)}
}
