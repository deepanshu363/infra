param(
  [int]$FromBuild = 2,
  [string]$ScriptPath = "c:/Users/DeepanshuAggarwal/jarvis/ORST-5316_w2k22-csi-orbit_verify.groovy"
)
. "c:/Users/DeepanshuAggarwal/jarvis/.claude/scripts/load-env.ps1"
if ($PSVersionTable.PSVersion.Major -lt 7) {
  if (-not ('TrustAllCertsPolicy' -as [type])) {
    Add-Type @"
using System.Net; using System.Security.Cryptography.X509Certificates;
public class TrustAllCertsPolicy : ICertificatePolicy { public bool CheckValidationResult(ServicePoint s, X509Certificate c, WebRequest r, int p){return true;} }
"@
  }
  [System.Net.ServicePointManager]::CertificatePolicy = New-Object TrustAllCertsPolicy
  [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
}
$auth = "Basic " + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("$($env:JENKINS_USER):$($env:JENKINS_TOKEN)"))
$root = "https://jenkins-qa.orbit.corp.entsec.com/product/proteto"
$job  = "$root/job/ProTeTo/job/Tools_Validation/job/VisualStudioTest"
$script = Get-Content -Raw -Path $ScriptPath

# session + crumb (crumb is session-bound)
$c = Invoke-RestMethod -Uri "$root/crumbIssuer/api/json" -Headers @{ Authorization = $auth } -SessionVariable sess
$sess.Headers["Authorization"] = $auth
$sess.Headers[$c.crumbRequestField] = $c.crumb

# Replay endpoint: POST <build>/replay/run with mainScript (runs under the same job identity => same Radar row)
$form = @{ mainScript = $script }
try {
  Invoke-RestMethod -Uri "$job/$FromBuild/replay/run" -WebSession $sess -Method POST -Body $form
  Write-Output "REPLAY POST ok from #$FromBuild"
} catch {
  Write-Output "REPLAY failed: $($_.Exception.Message)"
  exit 1
}
Start-Sleep 4
$j = Invoke-RestMethod -Uri "$job/api/json?tree=nextBuildNumber,lastBuild[number,building]" -Headers @{ Authorization = $auth }
Write-Output "nextBuildNumber=$($j.nextBuildNumber)  lastBuild#=$($j.lastBuild.number) building=$($j.lastBuild.building)"
