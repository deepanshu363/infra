param (
    [Parameter(Mandatory=$true)][string]$computerName,
    [Parameter(Mandatory=$true)][string]$domainName,
    [Parameter(Mandatory=$true)][string]$domainUsername,
    [Parameter(Mandatory=$true)][string]$domainPassword,
    [Parameter(Mandatory=$false)][string]$dnsIP
)
#Stop on first error {Stop|Continue}
$ErrorActionPreference = "Stop"

# The current path of the script.
$scriptPath = split-path -parent $MyInvocation.MyCommand.Definition

powershell -ExecutionPolicy Unrestricted -File ${scriptPath}\NPS-Set-Autologon-localhost.ps1 $computerName

powershell -ExecutionPolicy Unrestricted -File ${scriptPath}\NPS-Set-ACLs.ps1

Write-Host "$(Get-Date) Adding $domainName\$domainUsername to the Administrators group"
net localgroup Administrators "$domainName\$domainUsername" /add

if($LASTEXITCODE -eq 0 -or $LASTEXITCODE -eq 2)
{
    Write-Host "$(Get-Date) Successfully added $domainName\$domainUsername to the Administrators group"
}
else
{
    Write-Host "ExitCode $LASTEXITCODE"
    Write-Host "$(Get-Date) Failed to add $domainName\$domainUsername to the Administrators group"
    # FedRAMP
    # I would love to keep this here, but the W10x64 and W10x86 VMs are having trust issues
    # after joining the domain but before the reboot. Fixed with CDA-AddUserToAdminGroup.ps1
    exit 99
}

powershell -ExecutionPolicy Unrestricted -File ${scriptPath}\NPS-Set-Autologon-domain.ps1 -domain $domainName -user $domainUsername -pass $domainPassword

powershell -ExecutionPolicy Unrestricted -File ${scriptPath}\NPS-Set-ACLs.ps1 -domain $domainName -user $domainUsername

Write-Host "$(Get-Date) Getting the domain of the machine"
wmic computersystem get domain
$cmdOutput=$(wmic computersystem get domain)
$currentDomain=$cmdOutput -ireplace "Domain", ""
$currentDomainTrimmed="$currentDomain".Trim()
Write-Host "$(Get-Date) currentdomain=$currentDomainTrimmed"
wmic computersystem get domain > "$scriptPath\\domain.txt"

Write-Host "$(Get-Date) Calling gpupdate /force"
gpupdate /force

#Write-Host "$(Get-Date) Services running after gpupdate"
#net start

Write-Host "$(Get-Date) Calling ipconfig /registerdns"
ipconfig /registerdns

[Console]::Out.Flush()