$ErrorActionPreference = 'Stop'
$dir = 'C:\Users\DeepanshuAggarwal\jarvis\reports\child_logs_13'
$logs = Get-ChildItem $dir -Filter *.log

foreach ($f in $logs) {
    Write-Host ""
    Write-Host "============================================================"
    Write-Host "  $($f.Name)   [$([math]::Round($f.Length/1KB)) KB]"
    Write-Host "============================================================"

    $content = Get-Content -LiteralPath $f.FullName

    # 1) CDA provisioning evidence — is this node provisioning via NPS/CDA (Ashbourne) or K8s?
    Write-Host ""
    Write-Host "-- CDA / provisioning API calls (first 8): --"
    $content | Select-String -Pattern 'CDAAPI/(createPod|freeLease|checkPod|getPod)|orbit-provisioner|createNode|"cloud"|"cloudNodeType"|ashbourne|Ashbourne|GCP|gcp|"provider"' -SimpleMatch:$false |
        Select-Object -First 8 |
        ForEach-Object { "   L$($_.LineNumber): $($_.Line.Trim())" } |
        Write-Host

    Write-Host ""
    Write-Host "-- CDA createPod payload/response (Machine Name, Config_Id, provider): --"
    $content | Select-String -Pattern "Machine_Changes|Config_Id|createPod|POST /Services/Provisioning/CDAAPI/createPod|GetGCPImage|VMWARE|AwsAvailabilityZone|GcpProvisioner|azure|AWS|Zone|Region" |
        Select-Object -First 12 |
        ForEach-Object { "   L$($_.LineNumber): $($_.Line.Trim())" } |
        Write-Host

    # 2) Failure signature — where did the stage fail?
    Write-Host ""
    Write-Host "-- Failure signatures: --"
    $content | Select-String -Pattern '\[FAILURE IN|TimeoutError|Connection to .* timed out|Connection refused|Max retries exceeded|HTTPError|HTTPSConnectionPool|CDA Machine not found|Signing (failed|error)|SigningException|signing\.exception|ERROR \[node\(\)\]|Error : script returned|ERROR: script returned|Traceback|401 Client Error|403 Client Error|404 Client Error|500 Server Error|502 Server Error|503 Server Error|504 Server Error|connection timed out|WinError 10060|Errno 110' |
        Select-Object -First 15 |
        ForEach-Object { "   L$($_.LineNumber): $($_.Line.Trim())" } |
        Write-Host

    # 3) Last "AWS SHA2 Signing Test" or "Signing Test" block markers
    Write-Host ""
    Write-Host "-- Stage markers & final FINISHED STAGE lines: --"
    $content | Select-String -Pattern 'FINISHED STAGE|STAGE RESULTS SUMMARY|Build KPI|AWS SHA2 Signing Test|Signing Test|Mac OSX Signing|Android Signing|Linux Kernel Signing|Add Orbit|Add Artifactory' |
        Select-Object -Last 20 |
        ForEach-Object { "   L$($_.LineNumber): $($_.Line.Trim())" } |
        Write-Host
}
