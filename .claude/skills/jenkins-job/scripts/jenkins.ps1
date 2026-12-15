param(
    [Parameter(Mandatory=$true)][ValidateSet('whoami','jobs','status','console','config','trigger')]
    [string]$Action,
    [string]$Url,
    [string]$Build = 'lastBuild',
    [int]$ConsoleTail = 200,
    [hashtable]$Params = @{}
)

$ErrorActionPreference = 'Stop'

# Auto-load secrets from settings.local.json if env vars not already set.
. "$PSScriptRoot\..\..\..\scripts\load-env.ps1"

if (-not $env:JENKINS_USER -or -not $env:JENKINS_TOKEN) {
    Write-Error "JENKINS_USER and JENKINS_TOKEN must be set. Fill them in .claude/settings.local.json."
    exit 1
}

# PS 5.1 cert bypass (corp internal CAs). Skip on PS 7+ where Invoke-RestMethod has -SkipCertificateCheck.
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

# Resolve target base URL.
$base = if ($Url) {
    $Url.TrimEnd('/')
} elseif ($env:JENKINS_URL_QA) {
    $env:JENKINS_URL_QA.TrimEnd('/')
} else {
    Write-Error "Must pass -Url or set JENKINS_URL_QA in settings.local.json."
    exit 1
}

function Invoke-Jenkins($path, $method = 'GET', $body = $null) {
    $args = @{
        Uri      = "$base$path"
        Headers  = $headers
        Method   = $method
    }
    if ($body) { $args.Body = $body }
    return Invoke-RestMethod @args
}

switch ($Action) {
    'whoami' {
        $w = Invoke-Jenkins "/whoAmI/api/json"
        [PSCustomObject]@{
            Name          = $w.name
            Authenticated = $w.authenticated
            Authorities   = ($w.authorities -join ',')
            ApiTokenBase  = $base
        } | Format-List
    }
    'jobs' {
        # List immediate children at the current $base (works for instance root, folder, or any item).
        $r = Invoke-Jenkins "/api/json?tree=jobs[name,url,_class,color,lastBuild[number,result,timestamp]]"
        $r.jobs | ForEach-Object {
            $lb = if ($_.lastBuild) { "#$($_.lastBuild.number) $($_.lastBuild.result)" } else { "no-builds" }
            [PSCustomObject]@{
                Type     = ($_._class -replace '.*\.','')
                Name     = $_.name
                Color    = $_.color
                LastBuild = $lb
                Url      = $_.url
            }
        } | Format-Table -AutoSize
    }
    'status' {
        $data = Invoke-Jenkins "/$Build/api/json"
        [PSCustomObject]@{
            Name      = $data.fullDisplayName
            Result    = $data.result
            Building  = $data.building
            DurationS = if ($data.duration) { [math]::Round($data.duration / 1000, 1) } else { 0 }
            StartedBy = ($data.actions | Where-Object { $_._class -match 'CauseAction' } | ForEach-Object { $_.causes.userName } | Select-Object -First 1)
            Url       = $data.url
        } | Format-List
    }
    'console' {
        $log = Invoke-Jenkins "/$Build/consoleText"
        $lines = $log -split "`r?`n"
        if ($ConsoleTail -gt 0 -and $lines.Count -gt $ConsoleTail) {
            ($lines | Select-Object -Last $ConsoleTail) -join "`n"
            Write-Output "`n--- TRUNCATED: $($lines.Count) total lines, showing last $ConsoleTail ---"
        } else {
            $log
        }
    }
    'config' {
        Invoke-Jenkins "/config.xml"
    }
    'trigger' {
        Write-Warning "About to trigger a build at $base. Confirm with the user before running this in production."
        if ($Params.Count -gt 0) {
            $form = ($Params.GetEnumerator() | ForEach-Object { "$($_.Key)=$([uri]::EscapeDataString($_.Value))" }) -join '&'
            Invoke-Jenkins "/buildWithParameters" 'POST' $form | Out-Null
        } else {
            Invoke-Jenkins "/build" 'POST' | Out-Null
        }
        Write-Output "Triggered build on $base"
    }
}
