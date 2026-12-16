param (
    [Parameter(Mandatory=$true)][string]$domainName,
	[Parameter(Mandatory=$true)][string]$userName,
    [Parameter(Mandatory=$true)][string]$ouName
)

Import-Module Microsoft.PowerShell.Security
Import-Module ActiveDirectory

$ErrorActionPreference = "Stop"

Get-Service ADWS | Format-List -Property *

Get-ADDomainController -Server localhost

$pathAppend = "Microsoft.ActiveDirectory.Management\ActiveDirectory:://RootDSE/"
if($ouName -like 'computers') {
    $pathAppend = "{0}CN={1}" -f $pathAppend,$ouName
} else {
    $pathAppend = "{0}OU={1}" -f $pathAppend,$ouName
}

#$splitDomain = $domainName.split(".")
$domainName.split(".") | ForEach-Object {
  $pathAppend='{0},DC={1}' -f $pathAppend, $_
}

#$path = "AD:\CN=Computers,DC=jjjint,DC=jjj,DC=local"
# or
#$path = "AD:\OU=Clones,DC=jjjint,DC=jjj,DC=local"
$acl = Get-Acl -Path $pathAppend

$who = New-Object -TypeName System.Security.Principal.NTAccount -ArgumentList $domainName, $userName
$adrights = [System.DirectoryServices.ActiveDirectoryRights]::GenericAll            
$act = [System.Security.AccessControl.AccessControlType]::Allow            

$ace = New-Object System.DirectoryServices.ActiveDirectoryAccessRule -ArgumentList $who, $adrights, $act
$acl.AddAccessRule($ace)
Set-Acl -Path $pathAppend -AclObject $acl
