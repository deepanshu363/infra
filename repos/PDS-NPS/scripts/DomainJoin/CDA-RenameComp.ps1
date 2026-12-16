 param (
    [Parameter(Mandatory=$true)][string]$computerName,
    [Parameter(Mandatory=$false)][string]$userName
)

# The current path of the script.
$scriptPath = split-path -parent $MyInvocation.MyCommand.Definition

if (!$PSBoundParameters.ContainsKey('userName')) {
    $userName = Get-Content "${scriptPath}\\CDA-RenameComp-${computerName}.ini"
}

# Start 'Windows Time' service 
if((Get-Service W32Time).Status -ne "Running")
{ 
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

$majorVer = 0
$minorVer = 0
Try {
    $winVer = (Get-WmiObject win32_operatingsystem).Version
    $splitVer = $winVer.split("{.}")
    Write-Host "$(Get-Date) We got version ${winVer}"

    $majorVer = [int]$splitVer[0]
    $minorVer = [int]$splitVer[1]
} Catch {
    Write-Host "$(Get-Date) Error getting Windows Version number"
}

"$(Get-Date) Renaming computer to $computerName ..."
If ($majorVer -gt 7 -Or ($majorVer -eq 6 -And $minorVer -ge 2))
{
    Write-Host "$(Get-Date) Using Powershell"
    Rename-Computer -NewName $computerName

    # Disable Windows Defender Firewall : AUTOMATIOO-6136
    Write-Host "$(Get-Date) Disable Windows Defender Firewall."
    Set-NetFirewallProfile -Profile Domain,Public,Private -Enabled False
} Else {
    Write-Host "$(Get-Date) Using WMI"
    (Get-WmiObject Win32_ComputerSystem).Rename($computerName)

    # Disable Windows Defender Firewall : AUTOMATIOO-7784
    # Don't disable Windows Defender Firewall : AUTOMATIOO-13093
    # Write-Host "$(Get-Date) Disable Windows Firewall
    #"netsh advfirewall set allprofiles state off
}

Write-Host "$(Get-Date) Making sure Adminsitrator can AutoLogon 5 times..."
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoLogonCount /t REG_DWORD /d 5 /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoAdminLogon /t REG_SZ /d 1 /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultDomainName /t REG_SZ /d $computerName /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultUserName /t REG_SZ /d $userName /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultPassword /t REG_SZ /d Welcome2mcafee /f

Write-Host "$(Get-Date) Setting ACLs on c:\Automation folder for Everyone"
Try {
    $everyoneUser = New-Object System.Security.Principal.SecurityIdentifier("S-1-1-0")
    $everyoneRule = New-Object System.Security.AccessControl.FileSystemAccessRule($everyoneUser,"FullControl","Allow")

    $acl = Get-ACL C:\Automation
    $acl.SetAccessRule($everyoneRule)

    foreach ($file in $(Get-ChildItem C:\Automation -recurse)) {
        Set-ACL -Path $File.Fullname -AclObject $acl
    }
} Catch {
    Write-Host "$(Get-Date) Error setting ACLs on c:\Automation for Everyone. Hopefully not a big deal..."
}

[Console]::Out.Flush()
