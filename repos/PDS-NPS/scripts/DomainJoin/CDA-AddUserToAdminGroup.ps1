
param (
    [Parameter(Mandatory=$true)][string]$domainName,
    [Parameter(Mandatory=$true)][string]$domainUsername
)
#Stop on first error {Stop|Continue}
$ErrorActionPreference = "Stop"

$adm = "Administrator"
$pass = ConvertTo-SecureString "Welcome2mcafee" -AsPlainText -Force
$cred = New-Object System.Management.Automation.PSCredential $adm,$pass

$cmd = "net localgroup Administrators $domainName\$domainUsername /add"

Write-Host "$(Get-Date) Adding $domainName\$domainUsername to the Administrators group"
Start-Process "C:\windows\system32\cmd.exe" -Cred $cred -ArgumentList "/c","$cmd"

net localgroup Administrators
