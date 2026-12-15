param([int]$Build = 2, [int]$MaxMin = 25)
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
$deadline = (Get-Date).AddMinutes($MaxMin)
while ((Get-Date) -lt $deadline) {
  Start-Sleep 20
  try { $st = Invoke-RestMethod -Uri "$job/$Build/api/json?tree=building,result" -Headers $auth -ErrorAction Stop } catch { continue }
  if ($st.building -eq $false -and $st.result) {
    "BUILD #$Build FINISHED result=$($st.result)"
    $log = (Invoke-RestMethod -Uri "$job/$Build/consoleText" -Headers $auth) -split "`r?`n"
    "----- relevant lines -----"
    $log | Select-String -Pattern "VS |Visual Studio|devenv|version|installed|PASS|FAIL|error|Error|exit code|Build passed|Build failed|not recognized|is not" |
      Select-Object -Last 40 | ForEach-Object { $_.ToString().Trim() }
    exit 0
  }
}
"TIMEOUT after $MaxMin min - build #$Build still running"
