param(
    [Parameter(Mandatory=$true)][ValidateSet('qa','prod')]
    [string]$Env
)

$ErrorActionPreference = 'Stop'
. "C:/Users/DeepanshuAggarwal/jarvis/.claude/scripts/load-env.ps1"

if ($PSVersionTable.PSVersion.Major -lt 7) {
    if (-not ('TrustAllCertsPolicy' -as [type])) {
        Add-Type @"
            using System.Net;
            using System.Security.Cryptography.X509Certificates;
            public class TrustAllCertsPolicy : ICertificatePolicy {
                public bool CheckValidationResult(ServicePoint sp, X509Certificate cert, WebRequest req, int prob) { return true; }
            }
"@
    }
    [System.Net.ServicePointManager]::CertificatePolicy = New-Object TrustAllCertsPolicy
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
}

$base = if ($Env -eq 'qa') { $env:JENKINS_URL_QA } else { $env:JENKINS_URL_PROD }
$base = $base.TrimEnd('/') + '/product/proteto'

$pair = "$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"
$basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($pair))
$headers = @{ Authorization = "Basic $basic" }

$multibranch = @()
$folderClasses = @(
    'com.cloudbees.hudson.plugins.folder.Folder',
    'jenkins.branch.OrganizationFolder'
)
$multibranchClass = 'org.jenkinsci.plugins.workflow.multibranch.WorkflowMultiBranchProject'

function Crawl($url, $depth) {
    if ($depth -gt 6) { return }
    try {
        $r = Invoke-RestMethod -Uri "$url/api/json?tree=jobs[name,url,_class]" -Headers $headers -Method GET
    } catch {
        Write-Host "ERR at $url : $_" -ForegroundColor Yellow
        return
    }
    foreach ($j in $r.jobs) {
        if ($j._class -eq $multibranchClass) {
            Write-Host "[MB] $($j.url)" -ForegroundColor Green
            $script:multibranch += $j.url
        } elseif ($folderClasses -contains $j._class) {
            Crawl $j.url.TrimEnd('/') ($depth + 1)
        }
    }
}

Write-Host "Crawling $base ..." -ForegroundColor Cyan
# Top-level: /product/proteto returns the ProTeTo instance which has one job named ProTeTo
$top = Invoke-RestMethod -Uri "$base/api/json?tree=jobs[name,url,_class]" -Headers $headers -Method GET
foreach ($j in $top.jobs) {
    Write-Host "Top: $($j.name) ($($j._class))"
    if ($j._class -eq $multibranchClass) {
        $script:multibranch += $j.url
    } elseif ($folderClasses -contains $j._class) {
        Crawl $j.url.TrimEnd('/') 1
    }
}

Write-Host ""
Write-Host "===== MULTIBRANCH JOBS FOUND ($($multibranch.Count)) =====" -ForegroundColor Cyan
$multibranch | ForEach-Object { Write-Host $_ }

# Write to state file
$outFile = "C:/Users/DeepanshuAggarwal/jarvis/.claude/state/multibranch_$Env.txt"
$multibranch | Out-File -Encoding utf8 $outFile
Write-Host ""
Write-Host "Wrote $outFile"
