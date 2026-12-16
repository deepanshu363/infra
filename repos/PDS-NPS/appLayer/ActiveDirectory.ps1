$domainName = $args[0]
$domainUsername = $args[1]
$domainPassword = $args[2]
install-windowsfeature AD-Domain-Services
Install-WindowsFeature NET-Framework-45-Features
Import-Module ADDSDeployment

# The current path of the script.
$scriptPath = split-path -parent $MyInvocation.MyCommand.Definition

Write-Host "script path is ${scriptPath}"

Write-Host  "hostname is ${env:COMPUTERNAME}"

# $domainName = "${podNumber}Interop.com"
$netBiosName = $domainName.Split("{.}")[0]
Write-Host "Net bios Name is   ${netBiosName}"

$password = ConvertTo-SecureString "Welcome2mcafee" –AsPlainText –Force
$command = Install-ADDSForest -CreateDnsDelegation:$false -DatabasePath “C:\Windows\NTDS” -DomainMode “Win2012R2” -DomainName "${domainName}" -DomainNetbiosName "${netBiosName}" -ForestMode “Win2012R2” -InstallDns:$true -LogPath “C:\Windows\NTDS” -NoRebootOnCompletion:$true -SysvolPath “C:\Windows\SYSVOL” -Force:$true -SafeModeAdministratorPassword $password


"Setting up $domainUsername for AutoLogon"
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoAdminLogon /t REG_SZ /d 1 /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultUserName /t REG_SZ /d $domainUsername /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultPassword /t REG_SZ /d $domainPassword /f

If ($majorVer -gt 7 -Or ($majorVer -eq 6 -And $minorVer -ge 2)){
    $currentDomain=$((Get-CimInstance -ClassName Win32_ComputerSystem).Domain)
    echo $currentDomain
    echo $currentDomain > "$scriptPath\\domain.txt"
} else {
    $currentDomain=$(wmic computersystem get domain)
    echo $currentDomain
    echo $currentDomain > "$scriptPath\\domain.txt"
}