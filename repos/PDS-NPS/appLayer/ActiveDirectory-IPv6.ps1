$domainName = $args[0]
$domainUsername = $args[1]
$domainPassword = $args[2]

secedit /export /cfg c:\secpol.cfg
(gc C:\secpol.cfg).replace("MaximumPasswordAge = 1", "MaximumPasswordAge = 0") | Out-File C:\secpol.cfg

(gc C:\secpol.cfg).replace("PasswordComplexity = 1", "PasswordComplexity = 0") | Out-File C:\secpol.cfg
secedit /configure /db c:\windows\security\local.sdb /cfg c:\secpol.cfg /areas SECURITYPOLICY

Install-WindowsFeature AD-Domain-Services -IncludeManagementTools
Import-Module ADDSDeployment

# The current path of the script.
$scriptPath = split-path -parent $MyInvocation.MyCommand.Definition

Write-Host "script path is ${scriptPath}"

Write-Host  "hostname is ${env:COMPUTERNAME}"

# $domainName = "${podNumber}Interop.com"
$netBiosName = $domainName.Split("{.}")[0]
Write-Host "Net bios Name is   ${netBiosName}"

$password = ConvertTo-SecureString "Welcome2mcafee" –AsPlainText –Force
Install-ADDSForest -CreateDnsDelegation:$false -DomainName "${domainName}" -DomainNetbiosName "${netBiosName}" -InstallDns:$true -NoRebootOnCompletion -Force:$true -SafeModeAdministratorPassword $password

"Setting up $domainUsername for AutoLogon"
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoAdminLogon /t REG_SZ /d 1 /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultUserName /t REG_SZ /d $domainName\$domainUsername /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultPassword /t REG_SZ /d $domainPassword /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoLogonCount /t REG_DWORD /d 987 /f

wmic computersystem get domain
wmic computersystem get domain > "$scriptPath\\ad_domain.txt"