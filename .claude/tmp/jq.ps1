param([string]$Path, [string]$Method='GET', [string]$Body, [switch]$Raw)
# Small QA Jenkins helper: shared session + crumb for POSTs.
$ErrorActionPreference = 'Stop'
. "C:\Users\DeepanshuAggarwal\jarvis\.claude\scripts\load-env.ps1"
if (-not ('TrustAllCertsPolicy' -as [type])) {
Add-Type @"
using System.Net; using System.Security.Cryptography.X509Certificates;
public class TrustAllCertsPolicy : ICertificatePolicy { public bool CheckValidationResult(ServicePoint sp, X509Certificate c, WebRequest r, int p) { return true; } }
"@ }
[Net.ServicePointManager]::CertificatePolicy = New-Object TrustAllCertsPolicy
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$base = 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto'
$h = @{ Authorization = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("$($env:JENKINS_USER):$($env:JENKINS_TOKEN)")) }
$uri = if ($Path -match '^https?://') { $Path } else { "$base$Path" }
if ($Method -eq 'POST') {
    $c = Invoke-RestMethod "$base/crumbIssuer/api/json" -Headers $h -SessionVariable s
    $h[$c.crumbRequestField] = $c.crumb
    $r = Invoke-WebRequest $uri -Method POST -Headers $h -WebSession $s -Body $Body -ContentType 'application/x-www-form-urlencoded' -UseBasicParsing -MaximumRedirection 0 -ErrorAction SilentlyContinue
    "HTTP $($r.StatusCode) Location=$($r.Headers.Location)"
} else {
    $r = Invoke-WebRequest $uri -Headers $h -UseBasicParsing
    $r.Content
}
