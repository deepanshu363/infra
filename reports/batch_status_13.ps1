$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\..\.claude\scripts\load-env.ps1" 2>$null
if (-not $env:JENKINS_TOKEN) {
    . "C:\Users\DeepanshuAggarwal\jarvis\.claude\scripts\load-env.ps1"
}

$base = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/NPS_Tests/job'
$pair = "$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"
$auth = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($pair))
$hdr = @{ Authorization = $auth }

# Child jobs extracted from load_main #13 console
$children = @(
    @{n='w2k16-ovf-orbit'; b=13},
    @{n='w2k16-unifiedendpoint-orbit'; b=13},
    @{n='osx12p66-x14-trellix-skyhigh-orbit'; b=13},
    @{n='w2k22-orbit'; b=13},
    @{n='w2k16-ens-orbit'; b=13},
    @{n='w2k22-docker-orbit'; b=13},
    @{n='mlos3_latest'; b=13},
    @{n='amazon_linux2023'; b=13},
    @{n='ole7.9_latest'; b=13},
    @{n='rhel72'; b=13},
    @{n='rhel76'; b=13},
    @{n='ubuntu1404'; b=13},
    @{n='w2k16-latest-orbit'; b=13},
    @{n='ubuntu1604'; b=13},
    @{n='linux-centos6-orbit'; b=13},
    @{n='w2k22-csi-orbit'; b=13},
    @{n='linux-mlos3-tie-orbit'; b=16},
    @{n='linux-ubuntu22-orbit'; b=13},
    @{n='osx15-x26-skyhigh-orbit'; b=13},
    @{n='osx12p66-x14-unifiedendpoint-orbit'; b=13},
    @{n='w2k16-base-orbit'; b=13},
    @{n='w2k16-dlp-orbit'; b=13},
    @{n='osx12p5-x13-orbit'; b=13},
    @{n='osx12p66-x14-trellix-orbit'; b=13},
    @{n='osx11p65-x12-orbit'; b=13},
    @{n='osx11p65-x12-skyhigh-orbit'; b=13},
    @{n='osx11p52-x11-orbit'; b=13},
    @{n='debian9_latest'; b=13},
    @{n='rhel81_latest'; b=13},
    @{n='ubuntu1804_latest'; b=13},
    @{n='linux-RHELS9x64-orbit-image-builder'; b=13},
    @{n='centos7_latest'; b=13},
    @{n='debian10'; b=13},
    @{n='amazon_linux2'; b=17},
    @{n='oel6'; b=13},
    @{n='debian11'; b=13},
    @{n='rhel7.9'; b=13},
    @{n='rhel80'; b=13},
    @{n='sles12'; b=13},
    @{n='w11ARM64-orbit'; b=13},
    @{n='linux-centos9x64-orbit-image-builder'; b=13},
    @{n='sles15'; b=13},
    @{n='w2k16-bfa-orbit'; b=13},
    @{n='w2k16-avengine-orbit'; b=14},
    @{n='w2k16-DXL-orbit'; b=13},
    @{n='ubuntu2004'; b=13},
    @{n='w2k16-ensw-orbit'; b=13},
    @{n='w2k16-orbit'; b=13},
    @{n='w2k16-vscore-fips-orbit'; b=13},
    @{n='rhel9'; b=13},
    @{n='ubuntu2204'; b=13},
    @{n='w2k16-vscore-orbit'; b=13},
    @{n='w2k22-avengine-orbit'; b=13},
    @{n='w2k22-DXL-orbit'; b=13},
    @{n='w2k22-DLPAgent-orbit'; b=13},
    @{n='w2k22-echelon-orbit'; b=13},
    @{n='w2k22-ensw-orbit'; b=14},
    @{n='w2k22-siem-orbit'; b=13},
    @{n='w2k22-scp-orbit'; b=13},
    @{n='w2k22-epo-orbit'; b=13},
    @{n='w2k22-JCM-orbit'; b=13},
    @{n='linux-sles15sp6x64-orbit'; b=13},
    @{n='w2k22-oneDLP-orbit'; b=13},
    @{n='linux-ubuntu24-orbit'; b=13},
    @{n='osx14p1-x15-orbit'; b=13},
    @{n='linux-mlos3-orbit'; b=13},
    @{n='linux-centos7x64-orbit-image-builder'; b=13}
)

$results = @()
$counter = 0
foreach ($c in $children) {
    $counter++
    $urlEnc = [uri]::EscapeDataString($c.n)
    # Jenkins accepts both encoded and raw; folder-plugin URLs use raw names
    $url = "$base/$($c.n)/$($c.b)/api/json?tree=result,building,duration,timestamp,url"
    try {
        $r = Invoke-RestMethod -Headers $hdr -Uri $url -TimeoutSec 20
        $status = if ($r.building) { 'BUILDING' } else { $r.result }
        $durS = [math]::Round($r.duration / 1000)
        $results += [pscustomobject]@{
            Name = $c.n
            Build = $c.b
            Status = $status
            DurationS = $durS
            Url = $r.url
        }
    } catch {
        $results += [pscustomobject]@{
            Name = $c.n
            Build = $c.b
            Status = "ERR:$($_.Exception.Message.Split("`n")[0])"
            DurationS = 0
            Url = "$base/$($c.n)/$($c.b)/"
        }
    }
}

$results | Sort-Object Status, Name | Format-Table -AutoSize | Out-String -Width 200
$results | Export-Csv -NoTypeInformation -Path C:\Users\DeepanshuAggarwal\jarvis\reports\load_main_13_children.csv
"`n=== SUMMARY ==="
$results | Group-Object Status | Sort-Object Count -Descending | Format-Table Name, Count -AutoSize | Out-String -Width 100
