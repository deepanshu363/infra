$ErrorActionPreference = 'Stop'
. "C:\Users\DeepanshuAggarwal\jarvis\.claude\scripts\load-env.ps1"

$base = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job'
$pair = "$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"
$auth = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($pair))
$hdr = @{ Authorization = $auth }

$outDir = 'C:\Users\DeepanshuAggarwal\jarvis\reports\child_logs_13'
$samples = @('osx12p66-x14-unifiedendpoint-orbit','w11ARM64-orbit')

foreach ($n in $samples) {
    $log = (Invoke-WebRequest -Headers $hdr -Uri "$base/$n/13/consoleText" -TimeoutSec 60 -UseBasicParsing).Content
    Set-Content -Encoding utf8 -Path (Join-Path $outDir "NEW__$n.log") -Value $log
    Write-Host ""
    Write-Host "============================================================"
    Write-Host "  $n #13"
    Write-Host "============================================================"
    $lines = $log -split "`n"

    Write-Host "-- Stage-summary + failure lines --"
    $lines | Select-String -Pattern 'STAGE RESULTS SUMMARY|\[FAILURE\]|- .+: script returned|FAILURE REASONS|--- \[FAILURE IN|mac-fastsigningsvr|TimeoutError|Connection to|Max retries|WinError|Errno 110|Mac OSX Signing|AWS SHA2 Signing Test|CDA Machine not found|Overall build result' |
        ForEach-Object { "L$($_.LineNumber): $($_.Line.Trim())" } |
        Select-Object -First 40 |
        Write-Host
}
