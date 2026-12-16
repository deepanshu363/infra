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
    [Parameter(Mandatory=$false)][string]$ouPath # New Parameter for OU (e.g., "OU=ClonesGCP,DC=cda,DC=bea,DC=lab")
)
#Stop on first error {Stop|Continue}
$ErrorActionPreference = "Stop"

# The current path of the script.
$scriptPath = split-path -parent $MyInvocation.MyCommand.Definition

# Rename without restart:
Write-Host "$(Get-Date) Starting hostname before rebootless rename: '$(hostname)'"
Remove-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Services\Tcpip\Parameters" -name "Hostname" 
Remove-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Services\Tcpip\Parameters" -name "NV Hostname" 
Set-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Control\Computername\Computername" -name "Computername" -value $ComputerName
Set-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Control\Computername\ActiveComputername" -name "Computername" -value $ComputerName
Set-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Services\Tcpip\Parameters" -name "Hostname" -value $ComputerName
Set-ItemProperty -path "HKLM:\SYSTEM\CurrentControlSet\Services\Tcpip\Parameters" -name "NV Hostname" -value  $ComputerName
Set-ItemProperty -path "HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion\Winlogon" -name "AltDefaultDomainName" -value $ComputerName
Set-ItemProperty -path "HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion\Winlogon" -name "DefaultDomainName" -value $ComputerName
Write-Host "$(Get-Date) Ending hostname after rebootless rename: '$(hostname)'"

Write-Host "$(Get-Date) Calling NPS-Set-Autologon-localhost"
powershell -ExecutionPolicy Unrestricted -File ${scriptPath}\NPS-Set-Autologon-localhost.ps1

Write-Host "$(Get-Date) Done with NPS-Set-Autologon-localhost.  Calling NPS-Set-ACLs"
powershell -ExecutionPolicy Unrestricted -File ${scriptPath}\NPS-Set-ACLs.ps1
Write-Host "$(Get-Date) Done with NPS-Set-ACLs.  Setting up credentials"

$additionalAddCompParams = @{}
# If OU Path is provided, add it to the parameter splatting for Add-Computer
if ($PSBoundParameters.ContainsKey('ouPath') -and !([string]::IsNullOrWhiteSpace($ouPath))) {
    $additionalAddCompParams['OUPath'] = $ouPath
    Write-Host "$(Get-Date) Target OU set to: $ouPath"
}

# Domain admin credentials
$domainAdmin = "$domainName\addme"
$domainPass = ConvertTo-SecureString "please" -AsPlainText -Force
# Set the domain controller based on the domain
$domainControllerFqdn = "cda-dc01.cda.bea.lab"
$podNum = $domainName.SubString(0, 3)
if($domainName -like "*.local") {
    $domainControllerFqdn = $podNum + "dc01." + $domainName
}
Write-Host "$(Get-Date) Domain DC = " + $domainControllerFqdn
Write-Host
$domainAdminCreds = New-Object System.Management.Automation.PSCredential($domainAdmin, $domainPass)

if($domainName -like "*.local")
{
    # We have to setup the DNS on each client so it knows how to talk to our own AD/DC server.
    #$dnsIP = ([System.Net.Dns]::GetHostByName($domainControllerFqdn).AddressList[0]).IPAddressToString
    Write-Host "$(Get-Date) IP of DC = " + $dnsIP
    Write-Host
    $theNic = Get-WmiObject Win32_NetworkAdapterConfiguration -filter "ipenabled = 'true'"
    $oldDnsOrder = $theNic.DNSServerSearchOrder
    Write-Host "$(Get-Date) Old DNS Order = " + $oldDnsOrder
    $newOrder = $dnsIP + " " + $oldDnsOrder
    if($oldDnsOrder -like $dnsIP)
    {
        Write-Host "$(Get-Date) DNS Search Order is already set"
    }
    else
    {
        $theNic.SetDNSServerSearchOrder($newOrder.Split(" "))
    }

    $theNicNow = Get-WmiObject Win32_NetworkAdapterConfiguration -filter "ipenabled = 'true'"
    Write-Host "$(Get-Date) New DNS Order = " + $theNicNow.DNSServerSearchOrder
    ipconfig /flushdns
}

if (!$PSBoundParameters.ContainsKey('domainUsername')) {
    # French and Russian (among some others) have a localized version of the 'Administrator' user.
    # This is how we consume it.
    $domainUsername = Get-Content "${scriptPath}\\CDA-RenameComp-${computerName}.ini"
}

# Start 'Windows Time' service
if((Get-Service W32Time).Status -ne "Running")
{
    Set-Service -Name W32Time -StartupType Automatic
    Write-Host "$(Get-Date) Starting Windows Time Service"
    Start-Service -Name W32Time
}

# Attempt to set the system time before we reboot.
Write-Host "$(Get-Date) Attempt to set the system time before we reboot."
w32tm /config /manualpeerlist:"time.corp.entsec.com" /syncfromflags:manual /reliable:yes /update
w32tm /config /update
w32tm /resync /rediscover

Write-Host "$(Get-Date) Prevent OSes from sleeping on battery"
powercfg.exe -change -monitor-timeout-dc 0
powercfg.exe -change -standby-timeout-dc 0
powercfg.exe -change -hibernate-timeout-dc 0

Write-Host "$(Get-Date) Prevent OSes from sleeping on AC power"
powercfg.exe -change -monitor-timeout-ac 0
powercfg.exe -change -standby-timeout-ac 0
powercfg.exe -change -hibernate-timeout-ac 0

# Only necessary for Win8+ for now... but run it for everyone... just because.
reg add "HKLM\Software\Policies\Microsoft\Windows\Personalization" /v NoLockScreen /t REG_DWORD /d 1 /f

#Write-Host "$(Get-Date) Disable all IPv6 except loopback (0x11 == 17 dec or 0xff == 255)"
#https://support.microsoft.com/en-us/help/929852/how-to-disable-ipv6-or-its-components-in-windows
#reg add "HKLM\SYSTEM\CurrentControlSet\Services\Tcpip6\Parameters" /v DisabledComponents /t REG_DWORD /d 17 /f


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
# Do not activate VL as server is unreachable in current network setup
Write-Host "Not activating VL"
<#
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
#>

If ("$env:COMPUTERNAME" -like "$computerName")
{
    Write-Host "$(Get-Date) Computer is already named correctly"
}
Else
{
    Write-Host "$(Get-Date) Renaming computer to $computerName ..."
    If ($majorVer -gt 7 -Or ($majorVer -eq 6 -And $minorVer -ge 2))
    {
        Write-Host "$(Get-Date) Using Powershell"
        Rename-Computer -NewName $computerName -ErrorAction SilentlyContinue
        Write-Host "$(Get-Date) Sleeping for five to ten seconds before continuing.  Apparently this helps?"
        Start-Sleep -Seconds (Get-Random -minimum 5 -maximum 10)
    }
    Else
    {
        Write-Host "$(Get-Date) We will rename this old OS after joining to the domain"
        <#
        Write-Host "$(Get-Date) Using WMI"
        $computer = Get-WmiObject -Class Win32_ComputerSystem
        #$result = $computer.Rename($computerName, ($domainAdminCreds.getnetworkcredential()).password, $domainAdminCreds.username)
        $result = $computer.Rename($computerName)
        Write-Host $result

        $result | foreach { $obj = $_; $_ | Get-Member -Type Property | where { $_.Name -notmatch "^_" } | foreach { "$($_.Name): $($obj.$($_.Name))" } }

        switch($result.ReturnValue)
        {
            0 { Write-Host "Success from Rename" }
            default
            {
                Write-Host "Error - return value of " $result.ReturnValue
                #[Environment]::Exit(3)
                throw
            }
        }
        #>
    }
}
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultDomainName /t REG_SZ /d $computerName /f

$joinSuccess = $False
if ($buildVer -lt 22000) { #if version is less than windows 11
    Write-Host "$(Get-Date) Getting current domain via WMIC"
    $cmdOutput = $(wmic computersystem get domain)
    $currentDomain = $cmdOutput -ireplace "Domain", ""
}
else {
    Write-Host "$(Get-Date) Getting current domain without WMIC"
    $currentDomain=$((Get-CimInstance -ClassName Win32_ComputerSystem).Domain)
}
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
    $timeout = 60
    $interval = 5
    Write-Host "$( Get-Date ) Joining $computerName to the $domainName domain..."
    If ($majorVer -gt 7 -Or ($majorVer -eq 6 -And $minorVer -ge 2))
    {
        # Disable Windows Defender Firewall : AUTOMATIOO-6136
        Write-Host "$( Get-Date ) Disable Windows Defender Firewall."
        Set-NetFirewallProfile -Profile Domain, Public, Private -Enabled False

        Try {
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
        # https://docs.microsoft.com/en-us/windows/win32/cimwin32prov/joindomainorworkgroup-method-in-class-win32-computersystem
        $NETSETUP_JOIN_DOMAIN = 1 # (0x00000001) Joins the computer to a domain. If this value is not specified, joins the computer to a workgroup.
        $NETSETUP_ACCT_CREATE = 2 # (0x00000002) Creates the account on the domain.
        $NETSETUP_ACCT_DELETE = 4 # (0x00000004)
        $NETSETUP_WIN9X_UPGRADE = 16 # (0x00000010) The join operation is occurring as part of an upgrade.
        $NETSETUP_DOMAIN_JOIN_IF_JOINED = 32 # (0x00000020) Allows a join to a new domain even if the computer is already joined to a domain.
        $NETSETUP_JOIN_UNSECURE = 64 # (0x00000040) Performs an unsecured join
        $NETSETUP_MACHINE_PWD_PASSED = 128 # (0x00000080)
        $NETSETUP_DEFER_SPN_SET = 256 # (0x00000100)
        #NETSETUP_JOIN_DC_ACCOUNT (0x00000200) // Allow the domain join if existing account is a domain controller.
        #NETSETUP_DONT_CONTROL_SERVICES (0x00004000) //When joining the domain don't force Netlogon service to start.
        #NETSETUP_SET_MACHINE_NAME (0x00008000) //When joining the domain for offline join only, set target machine hostname and NetBIOS name.

        $joinOptions = $NETSETUP_JOIN_DOMAIN + $NETSETUP_ACCT_CREATE + $NETSETUP_DOMAIN_JOIN_IF_JOINED
        #$joinUsername = "$(domainAdminCreds.username)@$(domainAdminCreds.domain)"
        $joinUsername = ($domainAdminCreds.getnetworkcredential()).UserName + "@" + ($domainAdminCreds.getnetworkcredential()).Domain

        $comp = (Get-WmiObject -Class Win32_ComputerSystem)
        Try
        {
            Write-Host "$( Get-Date ) Using WMI object to join domain using $joinUsername with options $joinOptions"
            # Note: WMI JoinDomainOrWorkGroup uses $ouPath as the first parameter inside the method if specified
            $addResult = $comp.JoinDomainOrWorkGroup($domainName, ($domainAdminCreds.getnetworkcredential()).Password, $joinUsername, $ouPath, $joinOptions)
        } Catch
        {
            Write-Host "-----"
            Write-Host $_
            Write-Host "-----"
            Write-Host "$(Get-Date) Sleeping for 15 seconds"
            ipconfig /flushdns
            Start-Sleep -s 15
            Write-Host "$( Get-Date ) Using WMI object to join domain after sleeping for 15 seconds"
            $addResult = $comp.JoinDomainOrWorkGroup($domainName, ($domainAdminCreds.getnetworkcredential()).Password, ($domainAdminCreds.getnetworkcredential()).UserName, $ouPath, $joinOptions)
        }
        #Write-Host $addResult
        $addResult | foreach { $obj = $_; $_ | Get-Member -Type Property | where { $_.Name -notmatch "^_" } | foreach { "$( $_.Name ): $( $obj.$( $_.Name ) )" } }

        Write-Host "$(Get-Date) returned from JoinDomainOrWorkGroup"

        switch ($addResult.ReturnValue)
        {
            0 { Write-Host "Success from JoinDomainOrWorkGroup" }
            5
            {
                Write-Error "Access is denied"
                #[Environment]::Exit(1)
                throw
            }
            87
            {
                Write-Host "The parameter is incorrect."
                throw
            }
            110
            {
                Write-Host "The system cannot open the specified object."
                throw
            }
            1323
            {
                Write-Host "Unable to update the password."
                throw
            }
            1326
            {
                Write-Host "Logon failure: unknown username or bad password."
                throw
            }
            1355
            {
                Write-Host "The specified domain either does not exist or could not be contacted."
                #[Environment]::Exit(2)
                throw
            }
            2224
            {
                # ReturnValue 2224 indicates 'The account already exists' which, for us, is not a big deal.
                # https://docs.microsoft.com/en-us/windows/win32/cimwin32prov/joindomainorworkgroup-method-in-class-win32-computersystem
                Write-Host "The account already exists. This is okay."
                #Write-Host "Throwing up"
                #[Environment]::Exit(2)
                #throw
            }
            2691
            {
                Write-Host "The machine is already joined to the domain already exists. This is okay."
            }
            2692
            {
                Write-Host "The machine is not currently joined to a domain."
                throw
            }
            default
            {
                Write-Host "Error - return value of " $result.ReturnValue
                #[Environment]::Exit(3)
                throw
            }
        }

        powershell -ExecutionPolicy Unrestricted -File $scriptPath\CDA-RemoveComputer.ps1 -domainName $domainName -computerName $computerName

        Write-Host "$( Get-Date ) Using WMI to rename the machine"
        $computer = Get-WmiObject -Class Win32_ComputerSystem
        $result = $computer.Rename($computerName, ($domainAdminCreds.getnetworkcredential()).Password, ($domainAdminCreds.getnetworkcredential()).UserName)
        #$result = $computer.Rename($computerName)
        #Write-Host $result

        $result | foreach { $obj = $_; $_ | Get-Member -Type Property | where { $_.Name -notmatch "^_" } | foreach { "$( $_.Name ): $( $obj.$( $_.Name ) )" } }

        Write-Host "$( Get-Date ) Done with Rename"
        switch ($result.ReturnValue)
        {
            0 { Write-Host "Success from Rename" }
            2224
            {
                # ReturnValue 2224 indicates 'The account already exists' which, for us, is not a big deal.
                # https://docs.microsoft.com/en-us/windows/win32/cimwin32prov/joindomainorworkgroup-method-in-class-win32-computersystem
                #Write-Host "The account already exists. This is okay."
                Write-Host "The account already exists. Throwing up."
                #[Environment]::Exit(2)
                throw
            }
            2691
            {
                Write-Host "The machine is already joined to the domain already exists. This is okay."
            }
            default
            {
                Write-Host "Error - return value of " $result.ReturnValue
                #[Environment]::Exit(3)
                throw
            }
        }

        #Write-Host "Done joining domain and renaming"
        #>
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
