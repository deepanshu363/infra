$ErrorActionPreference = 'Stop'
. "C:\Users\DeepanshuAggarwal\jarvis\.claude\scripts\load-env.ps1"

$base = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job'
$pair = "$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"
$auth = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($pair))
$hdr = @{ Authorization = $auth }

$samples = @(
    @{n='w2k16-base-orbit'; b=13; group='Win-2016'},
    @{n='w2k16-avengine-orbit'; b=14; group='Win-AVEngine'},
    @{n='w2k22-orbit'; b=13; group='Win-2022'},
    @{n='linux-mlos3-orbit'; b=13; group='Linux-mlos3'},
    @{n='linux-mlos3-tie-orbit'; b=16; group='Linux-mlos3-tie'},
    @{n='linux-centos9x64-orbit-image-builder'; b=13; group='Linux-centos9-imgbldr'},
    @{n='linux-centos7x64-orbit-image-builder'; b=13; group='Linux-centos7-imgbldr'},
    @{n='linux-RHELS9x64-orbit-image-builder'; b=13; group='Linux-RHELS9-imgbldr'},
    @{n='linux-centos6-orbit'; b=13; group='Linux-centos6'}
)

$outDir = 'C:\Users\DeepanshuAggarwal\jarvis\reports\child_logs_13'
if (!(Test-Path $outDir)) { New-Item -ItemType Directory -Path $outDir | Out-Null }

foreach ($s in $samples) {
    $url = "$base/$($s.n)/$($s.b)/consoleText"
    try {
        $log = Invoke-WebRequest -Headers $hdr -Uri $url -TimeoutSec 60 -UseBasicParsing
        $body = $log.Content
        $fp = Join-Path $outDir "$($s.group)__$($s.n).log"
        Set-Content -Encoding utf8 -Path $fp -Value $body
        $lines = $body -split "`n"
        Write-Host ""
        Write-Host "============================================================"
        Write-Host "[$($s.group)] $($s.n) #$($s.b)   ($($lines.Count) lines)  -> $fp"
        Write-Host "============================================================"
        # Show only the last 60 lines for triage in-terminal; full log written to file
        $lines | Select-Object -Last 60 | ForEach-Object { Write-Host $_ }
    } catch {
        Write-Host "ERROR fetching $($s.n) #$($s.b): $_"
    }
}
