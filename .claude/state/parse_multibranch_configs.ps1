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

$pair = "$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"
$basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($pair))
$headers = @{ Authorization = "Basic $basic" }

$urls = Get-Content "C:/Users/DeepanshuAggarwal/jarvis/.claude/state/multibranch_$Env.txt" | Where-Object { $_ -match '^https' }

$outDir = "C:/Users/DeepanshuAggarwal/jarvis/.claude/state/mb_configs_$Env"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

$results = @()
foreach ($u in $urls) {
    $u = $u.Trim()
    if (-not $u) { continue }
    $cfgUrl = $u.TrimEnd('/') + '/config.xml'
    try {
        $xml = Invoke-RestMethod -Uri $cfgUrl -Headers $headers -Method GET
    } catch {
        Write-Host "ERR $cfgUrl : $_" -ForegroundColor Yellow
        continue
    }
    # Persist raw XML for grep later
    $safe = ($u -replace 'https?://','' -replace '[^a-zA-Z0-9._-]','_')
    $xmlPath = Join-Path $outDir "$safe.xml"
    if ($xml -is [System.Xml.XmlDocument]) {
        $xml.OuterXml | Out-File -Encoding utf8 $xmlPath
        $xmlText = $xml.OuterXml
    } else {
        $xml | Out-File -Encoding utf8 $xmlPath
        $xmlText = [string]$xml
    }

    # Heuristic match: look for orbit-validation in any URL field
    $watchesOrbit = $xmlText -match 'orbit-validation'

    $results += [PSCustomObject]@{
        Url           = $u
        WatchesOrbit  = $watchesOrbit
        XmlPath       = $xmlPath
    }
}

$results | Where-Object { $_.WatchesOrbit } | ForEach-Object {
    Write-Host ""
    Write-Host "[ORBIT-VAL WATCHER] $($_.Url)" -ForegroundColor Green
    Write-Host "  config: $($_.XmlPath)"
}

Write-Host ""
Write-Host "Summary: $(($results | Where-Object {$_.WatchesOrbit}).Count) of $($results.Count) MB jobs watch orbit-validation"

$results | Export-Csv -NoTypeInformation "C:/Users/DeepanshuAggarwal/jarvis/.claude/state/mb_summary_$Env.csv"
