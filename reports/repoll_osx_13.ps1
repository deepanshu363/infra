$ErrorActionPreference = 'Stop'
. "C:\Users\DeepanshuAggarwal\jarvis\.claude\scripts\load-env.ps1"

$base = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job'
$pair = "$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"
$auth = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($pair))
$hdr = @{ Authorization = $auth }

$osx = @(
    'osx11p52-x11-orbit','osx11p65-x12-orbit','osx11p65-x12-skyhigh-orbit',
    'osx12p5-x13-orbit','osx12p66-x14-trellix-orbit','osx12p66-x14-trellix-skyhigh-orbit',
    'osx12p66-x14-unifiedendpoint-orbit','osx14p1-x15-orbit','osx15-x26-skyhigh-orbit',
    'w11ARM64-orbit'
)

$results = @()
foreach ($n in $osx) {
    $url = "$base/$n/13/api/json?tree=result,building,duration,timestamp,url"
    try {
        $r = Invoke-RestMethod -Headers $hdr -Uri $url -TimeoutSec 20
        $status = if ($r.building) { 'BUILDING' } else { $r.result }
        $results += [pscustomobject]@{ Name=$n; Status=$status; DurationS=[math]::Round($r.duration/1000); Url=$r.url }
    } catch {
        $results += [pscustomobject]@{ Name=$n; Status="ERR:$($_.Exception.Message.Split("`n")[0])"; DurationS=0; Url="$base/$n/13/" }
    }
}
$results | Sort-Object Status,Name | Format-Table -AutoSize | Out-String -Width 200

# Also probe load_main itself
$main = Invoke-RestMethod -Headers $hdr -Uri "https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job/load_main_job/13/api/json?tree=result,building,duration" -TimeoutSec 20
$b = $main.building; $r2 = $main.result; $d = [math]::Round($main.duration/1000)
"load_main_job #13 -- building=$b result=$r2 durationS=$d"
