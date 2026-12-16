# PSScriptAnalyzer - ignore creation of a SecureString using plain text for the contents of this script file
#[Diagnostics.CodeAnalysis.SuppressMessageAttribute('PSAvoidUsingConvertToSecureStringWithPlainText')]
#[Diagnostics.CodeAnalysis.SuppressMessageAttribute('PSAvoidUsingPlainTextForPassword')]

param (
    [Parameter(Mandatory=$true)][string]$computerName,
    [Parameter(Mandatory=$true)][string]$domainName,
    [Parameter(Mandatory=$true)][string]$domainUsername,
    [Parameter(Mandatory=$true)][string]$domainPassword,
    [Parameter(Mandatory=$false)][string]$dnsIP,
    [Parameter(Mandatory=$false)][string]$licenseKey,
    [Parameter(Mandatory=$false)][string]$isDataCenter,
    [Parameter(Mandatory=$false)][int]$skipReboot = 0,  # 0 = reboot, 1 = skip. Unfortanelty can't make this a bool due to NRA issues
    [Parameter(Mandatory=$false)][string]$ouPath # New Parameter for OU (e.g., "OU=ClonesGCP,DC=cda,DC=bea,DC=lab")
)
#Stop on first error {Stop|Continue}
$ErrorActionPreference = "Stop"

# The current path of the script.
$scriptPath = split-path -parent $MyInvocation.MyCommand.Definition

# Rename without restart:
Write-Host "Starting hostname before rebootless rename: '$(hostname)'"
Remove-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Services\Tcpip\Parameters" -name "Hostname"
Remove-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Services\Tcpip\Parameters" -name "NV Hostname"
Set-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Control\Computername\Computername" -name "Computername" -value $ComputerName
Set-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Control\Computername\ActiveComputername" -name "Computername" -value $ComputerName
Set-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Services\Tcpip\Parameters" -name "Hostname" -value $ComputerName
Set-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Services\Tcpip\Parameters" -name "NV Hostname" -value  $ComputerName
Set-ItemProperty -path "HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion\Winlogon" -name "AltDefaultDomainName" -value $ComputerName
Set-ItemProperty -path "HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion\Winlogon" -name "DefaultDomainName" -value $ComputerName
Write-Host "Ending hostname after rebootless rename: '$(hostname)'"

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

$licKey = ""
if ($PSBoundParameters.ContainsKey('licenseKey')) {
    $licKey = $licenseKey
}

$isDC = ""
if ($PSBoundParameters.ContainsKey('isDataCenter')) {
    $isDC = $isDataCenter
}

Write-Host "$(Get-Date) Calling slmgr.vbs to set KMS Server and Activate Windows"
Write-Host "$(Get-Date) Using us2appkms1.corp.entsec.com as KMS Server"
$pinfo = New-Object System.Diagnostics.ProcessStartInfo
$pinfo.FileName = "cmd.exe"
$pinfo.RedirectStandardError = $true
$pinfo.RedirectStandardOutput = $true
$pinfo.UseShellExecute = $false
$pinfo.Arguments = "/c C:\\Automation\\NodeProv\\WindowsLicense\\WindowsVolumeLicenseActivationTrellix.bat text eol=crlf $licKey $isDC"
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
# If OU Path is provided, add it to the parameter splatting for Add-Computer
if ($PSBoundParameters.ContainsKey('ouPath') -and !([string]::IsNullOrWhiteSpace($ouPath))) {
    $additionalAddCompParams['OUPath'] = $ouPath
    Write-Host "$(Get-Date) Target OU set to: $ouPath"
}


$joinSuccess = $False
$currentDomainTrimmed = "$currentDomain".Trim()
Write-Host "$(Get-Date) currentdomain=$currentDomainTrimmed"

if ("$currentDomainTrimmed" -like "$domainName") {
    Write-Host "$(Get-Date) Machine is already on the domain. We will short-circuit now."
    $joinSuccess = $True
}

If ($joinSuccess)
{
    Write-Host "$(Get-Date) This machine is already on the domain. Skip the Add-Computer and JoinDomainOrWorkGroup calls"
}
Else
{
    Write-Host "$(Get-Date) Joining $computerName to the $domainName domain..."
    If ($majorVer -gt 7 -Or ($majorVer -eq 6 -And $minorVer -ge 2))
    {
        Try {
            # Disable Windows Defender Firewall : AUTOMATIOO-6136
            Write-Host "$( Get-Date ) Disable Windows Defender Firewall."
            Set-NetFirewallProfile -Profile Domain, Public, Private -Enabled False

            Write-Host "$( Get-Date ) Running Add-Computer -DomainName $domainName"
            $addResult = Add-Computer -DomainName "$domainName" -credential $domainAdminCreds -PassThru -Verbose -force -Options JoinWithNewName, AccountCreate @additionalAddCompParams

            $timer = [Diagnostics.Stopwatch]::StartNew()
            While (!$addResult.HasSucceeded -And $timer.Elapsed.TotalSeconds -lt $timeout)
            {
                Start-Sleep -Seconds $interval
                Write-Host "$(Get-Date) Add-Computer is not yet complete, will check every $interval seconds for $timeout seconds."
            }
            $timer.Stop()

            If ($addResult.HasSucceeded) {
                Write-Host "$(Get-Date) Success joining with JoinWithNewName option"
                $joinSuccess = $True
            } Else {
                Write-Host "$(Get-Date) Some failure in joining with JoinWithNewName option"
            }
        } Catch {
            Write-Host "$(Get-Date) Caught failure attempting to add computer to domain with JoinWithNewName parameter will attempt without that parameter"
            Write-Host "----------"
            Write-Host $_
            Write-Host "----------"
        }

        # Try again just to be sure
        If ($joinSuccess) {
            Write-Host "$(Get-Date) Machine should be on the domain."
        } Else {
            Try {
                Write-Host "$( Get-Date ) Running Add-Computer -DomainName $domainName"
                $addResult = Add-Computer -DomainName "$domainName" -credential $domainAdminCreds -PassThru -force -Options AccountCreate @additionalAddCompParams

                $timer = [Diagnostics.Stopwatch]::StartNew()
                While (!$addResult.HasSucceeded -And $timer.Elapsed.TotalSeconds -lt $timeout)
                {
                    Start-Sleep -Seconds $interval
                    Write-Host "$(Get-Date) Add-Computer is not yet complete, will check every $interval seconds for $timeout seconds."
                }
                $timer.Stop()

                If ($addResult.HasSucceeded) {
                    Write-Host "$(Get-Date) Success joining without JoinWithNewName option"
                    $joinSuccess = $True
                } Else {
                    Write-Host "$(Get-Date) Some failure in joining without JoinWithNewName option"
                }
            } Catch {
                Write-Host "$(Get-Date) Caught failure attempting to add computer to domain without JoinWithNewName parameter"
                Write-Host "----------"
                Write-Host $_
                Write-Host "----------"
                throw "Failed to join $computerName to the domain"
            }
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
}

Write-Host "$(Get-Date) The Add-Computer call for $computerName was $(If ($joinSuccess) {'successful'} Else {'unsuccessful'})"
Write-Host "$(Get-Date) Calling Reset-ComputerMachinePassword"
Try {
    If ($majorVer -gt 7 -Or ($majorVer -eq 6 -And $minorVer -ge 2))
    {
        Reset-ComputerMachinePassword -Server $domainControllerFqdn -Credential $domainAdminCreds
    }
    Else
    {
        Reset-ComputerMachinePassword -Server $domainControllerFqdn
    }
} Catch {
    Write-Host "$(Get-Date) Error calling Reset-ComputerMachinePassword. Hopefully not a big deal..."
    Write-Host "-----"
    Write-Host $_
    Write-Host "-----"
}
#Write-Host "$(Get-Date) Services running after joining domain"
#net start

Write-Host "$(Get-Date) Adding $domainName\$domainUsername to the Administrators group"
net localgroup Administrators "$domainName\$domainUsername" /add

if($LASTEXITCODE -eq 0 -or $LASTEXITCODE -eq 2)
{
    Write-Host "$(Get-Date) Successfully added $domainName\$domainUsername to the Administrators group"
}
else
{
    Write-Host "$(Get-Date) Failed to add $domainName\$domainUsername to the Administrators group"
}

if($domainName -like "*.local") {
    $domainLocalAccount = $podNum + "intauto"
    Write-Host "$(Get-Date) Adding $domainName\$domainLocalAccount to the Administrators group"
    net localgroup Administrators "$domainName\$domainLocalAccount" /add
    if($LASTEXITCODE -eq 0 -or $LASTEXITCODE -eq 2)
    {
        Write-Host "$(Get-Date) Successfully added $domainName\$domainLocalAccount to the Administrators group"
    }
    else
    {
        Write-Host "$(Get-Date) Failed to add $domainName\$domainLocalAccount to the Administrators group"
    }
}

powershell -ExecutionPolicy Unrestricted -File ${scriptPath}\NPS-Set-Autologon-domain.ps1 -domain $domainName -user $domainUsername -pass $domainPassword

powershell -ExecutionPolicy Unrestricted -File ${scriptPath}\NPS-Set-ACLs.ps1 -domain $domainName -user $domainUsername

Write-Host "$(Get-Date) Getting the domain of the machine"
if ($buildVer -lt 22000) {
    wmic computersystem get domain
    $cmdOutput = $(wmic computersystem get domain)
    $currentDomain = $cmdOutput -ireplace "Domain", ""
}
else {
    $currentDomain=$((Get-CimInstance -ClassName Win32_ComputerSystem).Domain)
}
$currentDomainTrimmed = "$currentDomain".Trim()
Write-Host "$(Get-Date) currentdomain=$currentDomainTrimmed"
echo $currentDomain > "$scriptPath\\domain.txt"

Write-Host "$(Get-Date) Calling gpupdate /force"
gpupdate /force

#Write-Host "$(Get-Date) Services running after gpupdate"
#net start

Write-Host "$(Get-Date) Calling ipconfig /registerdns"
ipconfig /registerdns

Write-Host "$(Get-Date) Done with joinAndRename.ps1"

[Console]::Out.Flush()
