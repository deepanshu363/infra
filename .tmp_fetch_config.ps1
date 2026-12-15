$ErrorActionPreference = 'Stop'
. 'c:/Users/DeepanshuAggarwal/jarvis/.claude/scripts/load-env.ps1'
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
$r = Invoke-WebRequest -Uri 'https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Orb_Func_Tests/job/linux/config.xml' -Headers @{Authorization="Basic $basic"} -UseBasicParsing
[IO.File]::WriteAllText('C:/Users/DeepanshuAggarwal/jarvis/.tmp_proteto_linux.xml', $r.Content)
Write-Output "Bytes: $($r.Content.Length)"
