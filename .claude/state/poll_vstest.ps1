param([int]$Build = 2)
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
$auth = @{ Authorization = "Basic " + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("$($env:JENKINS_USER):$($env:JENKINS_TOKEN)")) }
$job = "https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Tools_Validation/job/VisualStudioTest"
$seen = $false
for ($i = 0; $i -lt 60; $i++) {
  try {
    $st = Invoke-RestMethod -Uri "$job/$Build/api/json?tree=building,result" -Headers $auth -ErrorAction Stop
  } catch {
    Write-Output "WAIT build #$Build not started yet"; Start-Sleep 10; continue
  }
  $seen = $true
  $log = ""
  try { $log = Invoke-RestMethod -Uri "$job/$Build/consoleText" -Headers $auth -ErrorAction Stop } catch {}
  $hit = $log -split "`r?`n" | Select-String -Pattern "CDA Machine not found|createPod|Creating pod|provision-node --label|is provisioned from template|Build failed|Build passed|VS |Visual Studio|devenv|exit code" | Select-Object -Last 4
  foreach ($h in $hit) { Write-Output ("LOG " + $h.ToString().Trim()) }
  if ($st.building -eq $false -and $st.result) {
    Write-Output "DONE build #$Build result=$($st.result)"
    break
  }
  Write-Output "TICK building=$($st.building)"
  Start-Sleep 10
}
if (-not $seen) { Write-Output "GIVEUP build #$Build never started" }
