# PSScriptAnalyzer - ignore creation of a SecureString using plain text for the contents of this script file
#[Diagnostics.CodeAnalysis.SuppressMessageAttribute('PSAvoidUsingConvertToSecureStringWithPlainText')]
#[Diagnostics.CodeAnalysis.SuppressMessageAttribute('PSAvoidUsingPlainTextForPassword')]

param (
    [Parameter(Mandatory=$true)][string]$computerName,
    [Parameter(Mandatory=$true)][string]$domainName,
    [Parameter(Mandatory=$true)][string]$domainUsername,
    [Parameter(Mandatory=$true)][string]$domainPassword,
    [Parameter(Mandatory=$false)][string]$dnsIP,
    [Parameter(Mandatory=$false)][int]$skipReboot = 0  # 0 = reboot, 1 = skip. Unfortanelty can't make this a bool due to NRA issues
)
#Stop on first error {Stop|Continue}
$ErrorActionPreference = "Stop"

# The current path of the script.
$scriptPath = split-path -parent $MyInvocation.MyCommand.Definition

# Domain admin credentials
$domainAdmin = "$domainName\addme"
$domainPass = ConvertTo-SecureString "please" -AsPlainText -Force
# Set the domain controller based on the domain
$domainControllerFqdn = "cda-dc01.cda.bea.lab"
$podNum = $domainName.SubString(0, 3)
if($domainName -like "*.local") {
    $domainControllerFqdn = $podNum + "dc01." + $domainName
}
Write-Host "Domain DC" + $domainControllerFqdn
Write-Host
$domainAdminCreds = New-Object System.Management.Automation.PSCredential($domainAdmin, $domainPass)

if($domainName -like "*.local")
{
    # We have to setup the DNS on each client so it knows how to talk to our own AD/DC server.
    #$dnsIP = ([System.Net.Dns]::GetHostByName($domainControllerFqdn).AddressList[0]).IPAddressToString
    Write-Host "IP of DC = " $dnsIP
    Write-Host
    $theNic = Get-WmiObject Win32_NetworkAdapterConfiguration -filter "ipenabled = 'true'"
    $oldDnsOrder = $theNic.DNSServerSearchOrder
    Write-Host "Old DNS Order = " + $oldDnsOrder
    $newOrder = $dnsIP + " " + $oldDnsOrder
    if($oldDnsOrder -like $dnsIP)
    {
        Write-Host "DNS Search Order is already set"
    }
    else
    {
        $theNic.SetDNSServerSearchOrder($newOrder.Split(" "))
    }

    $theNicNow = Get-WmiObject Win32_NetworkAdapterConfiguration -filter "ipenabled = 'true'"
    Write-Host "New DNS Order = " + $theNicNow.DNSServerSearchOrder
    ipconfig /flushdns

    Write-Host "Update DNS address to the IP of the DC machine"
    Set-DnsClientServerAddress -InterfaceAlias "*" -ServerAddresses ("$dnsIP")
    ipconfig /flushdns
}

# Determine the version of windows
$majorVer = 0
$minorVer = 0
Try {
    $winVer = (Get-WmiObject win32_operatingsystem).Version
    $splitVer = $winVer.split("{.}")
    Write-Host "$(Get-Date) We got version ${winVer}"

    $majorVer = [int]$splitVer[0]
    $minorVer = [int]$splitVer[1]
    $buildVer = [int]$splitVer[2]
} Catch {
    Write-Host "$(Get-Date) Error getting Windows Version number"
}

Write-Host "$(Get-Date) Services running before joining domain"
net start

Write-Host "$(Get-Date) Calling slmgr.vbs to set KMS Server and Activate Windows"
Write-Host "$(Get-Date) Using us2appkms1.corp.entsec.com as KMS Server"
$pinfo = New-Object System.Diagnostics.ProcessStartInfo
$pinfo.FileName = "cmd.exe"
$pinfo.RedirectStandardError = $true
$pinfo.RedirectStandardOutput = $true
$pinfo.UseShellExecute = $false
$pinfo.Arguments = "/c C:\\Automation\\NodeProv\\WindowsLicense\\WindowsVolumeLicenseActivationTrellix.bat"
$pinfo.Verb = "runas" # for elevation
$p = New-Object System.Diagnostics.Process
$p.StartInfo = $pinfo
$p.Start() | Out-Null
$p.WaitForExit()
$stdout = $p.StandardOutput.ReadToEnd()
$stderr = $p.StandardError.ReadToEnd()
Write-Host "$(Get-Date) Stdout: $stdout"
Write-Host "$(Get-Date) Stderr: $stderr"
Write-Host "$(Get-Date) Exit Code: " + $p.ExitCode

# https://stackoverflow.com/questions/5956862/how-to-use-a-powershell-variable-as-command-parameter
# https://jira-lvs.prod.mcafee.com/browse/AUTOMATIOO-4683
$additionalAddCompParams = @{}
If ($domainName -like 'beaqa.lab') {
    $additionalAddCompParams = @{
        OUPath = "OU=NoWSUS,DC=beaqa,DC=lab"
    }
}

Write-Host "$(Get-Date) Joining $computerName to the $domainName domain..."
If ($majorVer -gt 7 -Or ($majorVer -eq 6 -And $minorVer -ge 2))
{
    Write-Host "$(Get-Date) Using Powershell"
    Try {
        $addResult = Add-Computer -ComputerName $computerName -DomainName "$domainName" -credential $domainAdminCreds -PassThru -force -Options JoinWithNewName,AccountCreate @additionalAddCompParams
    } Catch {
        "Failed to add computer to domain with JoinWithNewName parameter so trying without it this time."
        $addResult = Add-Computer -ComputerName $computerName -DomainName "$domainName" -credential $domainAdminCreds -PassThru -force -Options AccountCreate @additionalAddCompParams
    }
} Else {
    Try
    {
        Write-Host "$( Get-Date ) Using Powershell without options"
        $addResult = Add-Computer -DomainName "$domainName" -credential $domainAdminCreds -PassThru @additionalAddCompParams
    } Catch
    {
        Write-Host "Sleeping for 15 seconds"
        ipconfig /flushdns
        Start-Sleep -s 15
        Write-Host "$( Get-Date ) Using Powershell without options after sleeping for 15 seconds"
        $addResult = Add-Computer -DomainName "$domainName" -credential $domainAdminCreds -PassThru @additionalAddCompParams
    }
}

Write-Host "$(Get-Date) Results from Add-Computer " $addResult.ComputerName " " $addResult.HasSucceeded

Write-Host "Sleeping for 15 seconds after Add-Computer`n"
Start-Sleep -s 15

Write-Host "$(Get-Date) Calling Reset-ComputerMachinePassword"
Try {
    $credential = New-Object System.Management.Automation.PSCredential ($domainAdmin, $domainPass)
    Reset-ComputerMachinePassword -Server $domainControllerFqdn -Credential $credential
} Catch {
    Write-Host "$(Get-Date) Error calling Reset-ComputerMachinePassword. Hopefully not a big deal..."
}

Write-Host "Sleeping for 10 seconds after Reset-ComputerMachinePassword`n"
Start-Sleep -s 10

Write-Host "$(Get-Date) Services running after joining domain"
net start

Write-Host "$(Get-Date) Adding $domainName\$domainUsername to the Administrators group"
net localgroup Administrators "$domainName\$domainUsername" /add

if($LASTEXITCODE -eq 0)
{
    Write-Host "$(Get-Date) Successfully added $domainName\$domainUsername to the Administrators group"
}
else
{
    Write-Host "$(Get-Date) Failed to add $domainName\$domainUsername to the Administrators group"
    # FedRAMP
    # I would love to keep this here, but the W10x64 and W10x86 VMs are having trust issues
    # after joining the domain but before the reboot. Fixed with CDA-AddUserToAdminGroup.ps1
    # exit 1
}

Write-Host "$(Get-Date) Setting up $domainUsername for AutoLogon"
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoAdminLogon /t REG_SZ /d 1 /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultDomainName /t REG_SZ /d $domainName /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultUserName /t REG_SZ /d $domainUsername /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultPassword /t REG_SZ /d $domainPassword /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoLogonCount /t REG_DWORD /d 987 /f

If ($majorVer -gt 7 -Or ($majorVer -eq 6 -And $minorVer -ge 2)){
    $cmdOutput=$((Get-CimInstance -ClassName Win32_ComputerSystem).Domain)
    echo $cmdOutput
    $currentDomain=$cmdOutput
    $currentDomainTrimmed="$currentDomain".Trim()
    Write-Host "$(Get-Date) currentdomain=$currentDomainTrimmed"
    echo $cmdOutput > "$scriptPath\\domain.txt"
} else {
    $cmdOutput=$(wmic computersystem get domain)
    echo $cmdOutput
    $currentDomain=$cmdOutput -ireplace "Domain", ""
    $currentDomainTrimmed="$currentDomain".Trim()
    Write-Host "$(Get-Date) currentdomain=$currentDomainTrimmed"
    echo $cmdOutput > "$scriptPath\\domain.txt"
}

Write-Host "$(Get-Date) Setting ACLs on c:\Automation folder for Everyone"
Try {
    $everyoneUser = New-Object System.Security.Principal.SecurityIdentifier("S-1-1-0")
    $everyoneRule = New-Object System.Security.AccessControl.FileSystemAccessRule($everyoneUser,"FullControl","Allow")

    $acl = Get-ACL c:\Automation
    $acl.SetAccessRule($everyoneRule)

    foreach ($file in $(Get-ChildItem C:\Automation -recurse)) {
        Set-ACL -Path $File.Fullname -AclObject $acl
    }
} Catch {
    Write-Host "$(Get-Date) Error setting ACLs on c:\Automation for Everyone. Hopefully not a big deal..."
}

Write-Host "$(Get-Date) Setting ACLs on c:\Automation folder for domain user $domainName\$domainUsername"
Try {
    $domainRule = New-Object System.Security.AccessControl.FileSystemAccessRule("$domainName\$domainUsername","FullControl","Allow")

    $acl = Get-ACL c:\Automation
    $acl.SetAccessRule($domainRule)

    foreach ($file in $(Get-ChildItem C:\Automation -recurse)) {
        Set-ACL -Path $File.Fullname -AclObject $acl
    }
} Catch {
    Write-Host "$(Get-Date) Error setting ACLs on c:\Automation for the domain user. Hopefully not a big deal..."
}

gpupdate /force

Write-Host "$(Get-Date) Services running after gpupdate"
net start

ipconfig /registerdns

echo y | gpupdate /target:user /sync
echo y | gpupdate /target:computer /sync

Write-Host "$(Get-Date) Datestamp after running both gpupdates"

function HttpPostYo
{
    param (
        [Parameter(Mandatory=$true)][string]$url
    )
    try
    {
        Write-Host "$(Get-Date) Url:     " $url

        $WebRequest = [System.Net.WebRequest]::Create($url)
        $WebRequest.Method = "POST"
        $WebRequest.ContentType = "application/json"
        $theReq = $WebRequest.GetResponse()
        $ResponseStream = $Response.GetResponseStream()
        $ReadStream = New-Object System.IO.StreamReader $ResponseStream
        $Data=$ReadStream.ReadToEnd()

        Write-Host "$(Get-Date) ${theReq}"
        Write-Host "$(Get-Date) Http Code: ${theReq.StatusCode}"

        if($theReq.StatusCode -eq 200 -Or $theReq.StatusCode -eq 201)
        {
            $statusCode = 0
        }
        Write-Host "$(Get-Date) Status: ${statusCode}"
    }
    catch
    {
        Write-Host "$(Get-Date) " ([string]$_)
    }
    #exit $statusCode
}

if ($SkipReboot -eq 0) {
    shutdown /r /f /t 5 /c "Shutdown via CDA-DomainJoin.ps1"
    Write-Host "$(Get-Date) We're on the domain now, so reboot in 5 seconds!"

    Write-Host "$(Get-Date) Datestamp after 5-second delayed shutdown"

    [Console]::Out.Flush()

    HttpPostYo -url "http://localhost:9092/v1.0/exit"
    # taskkill /IM NativeRestAgent.exe
}