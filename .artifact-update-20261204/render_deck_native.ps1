$ErrorActionPreference='Stop'
$taskRoot='D:\KMA\Fluxio\.artifact-update-20261204'
$app=$null
$deck=$null
$initialCount=0
try {
    $app=New-Object -ComObject PowerPoint.Application
    $initialCount=$app.Presentations.Count
    Write-Output 'Opening staged deck in PowerPoint'
    $deck=$app.Presentations.Open((Join-Path $taskRoot 'delivery\updated-deck.pptx'),-1,0,0)
    $imageDir=Join-Path $taskRoot 'powerpoint-renders'
    if(-not (Test-Path -LiteralPath $imageDir)){New-Item -ItemType Directory -Path $imageDir | Out-Null}
    $deck.Export($imageDir,'PNG',1280,720)
    [pscustomobject]@{Slides=$deck.Slides.Count;NativeTables17=$deck.Slides.Item(17).Shapes.Count;Output=$imageDir} | ConvertTo-Json
} finally {
    if($null -ne $deck){$deck.Close();[void][System.Runtime.InteropServices.Marshal]::ReleaseComObject($deck)}
    if($null -ne $app -and $initialCount -eq 0){$app.Quit();[void][System.Runtime.InteropServices.Marshal]::ReleaseComObject($app)}
}
