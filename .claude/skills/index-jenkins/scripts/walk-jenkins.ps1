param(
    [Parameter(Mandatory=$true)][string]$Url,
    [int]$MaxDepth = 4,
    [int]$MaxPerLevel = 200,
    [string[]]$SkipFolders = @('ADMIN')
)

$ErrorActionPreference = 'Stop'

. "$PSScriptRoot\..\..\..\scripts\load-env.ps1"

if (-not $env:JENKINS_USER -or -not $env:JENKINS_TOKEN) {
    Write-Error "JENKINS_USER and JENKINS_TOKEN required."
    exit 1
}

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

$basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"))
$headers = @{ Authorization = "Basic $basic" }

function Get-JenkinsJobs($base) {
    try {
        $r = Invoke-RestMethod -Uri "$($base.TrimEnd('/'))/api/json?tree=jobs[name,url,_class,color,lastBuild[number,result]]" -Headers $headers
        return $r.jobs
    } catch {
        return @()
    }
}

function Walk($base, $depth, $indent) {
    if ($depth -gt $MaxDepth) {
        Write-Output ("{0}- ... (max depth)" -f $indent)
        return
    }
    $jobs = Get-JenkinsJobs $base
    if (-not $jobs) { return }
    if ($jobs.Count -gt $MaxPerLevel) {
        Write-Output ("{0}- ({1} children, showing first {2})" -f $indent, $jobs.Count, $MaxPerLevel)
        $jobs = $jobs | Select-Object -First $MaxPerLevel
    }
    foreach ($j in $jobs) {
        $type = $j._class -replace '.*\.',''
        if ($type -match 'Folder|MultiBranch|Organization') {
            if ($SkipFolders -contains $j.name) {
                Write-Output ("{0}- {1}/ (skipped)" -f $indent, $j.name)
                continue
            }
            Write-Output ("{0}- {1}/" -f $indent, $j.name)
            Walk $j.url ($depth + 1) ("  $indent")
        } else {
            $lb = if ($j.lastBuild) { "#$($j.lastBuild.number) $($j.lastBuild.result)" } else { "no-builds" }
            Write-Output ("{0}- {1}  [{2}]" -f $indent, $j.name, $lb)
        }
    }
}

Write-Output "### Instance $Url"
Write-Output ""
Walk $Url 0 ""
