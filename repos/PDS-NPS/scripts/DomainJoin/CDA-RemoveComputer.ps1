# PSScriptAnalyzer - ignore creation of a SecureString using plain text for the contents of this script file
#[Diagnostics.CodeAnalysis.SuppressMessageAttribute('PSAvoidUsingConvertToSecureStringWithPlainText')]
#[Diagnostics.CodeAnalysis.SuppressMessageAttribute('PSAvoidUsingPlainTextForPassword')]

param (
    [Parameter(Mandatory=$true)][string]$domainName,
    [Parameter(Mandatory=$false)][string]$computerName
)
#Stop on first error {Stop|Continue}
$ErrorActionPreference = "Continue"

# New Computer Name
$domainAdmin = "$domainName\addme"
$domainPass = ConvertTo-SecureString "please" -AsPlainText -Force
$domainControllerFqdn = "cda-dc01.cda.bea.lab"

Write-Host "$(Get-Date) domainControllerFqdn = ${domainControllerFqdn}"

$domainAdminCreds = New-Object System.Management.Automation.PSCredential($domainAdmin, $domainPass)
$localPass = ConvertTo-SecureString "Welcome2mcafee" -AsPlainText -Force
$localAdminCreds = New-Object System.Management.Automation.PSCredential("Administrator", $localPass)

$compToRemove = $env:COMPUTERNAME
if (![string]::IsNullOrEmpty($computerName)) {
    $compToRemove = $computerName
}

Write-Host "$(Get-Date) compToRemove = ${compToRemove}"

$dcSession = New-PSSession -ComputerName $domainControllerFqdn -Authentication Kerberos -Credential $domainAdminCreds -Verbose
# Remove from Active Directory (AUTOMATIOO-4295)
Write-Host "$(Get-Date) Remove from Active Directory ${domainControllerFqdn}"
if($dcSession)
{
    Invoke-Command -Session $dcSession -ScriptBlock {
        param (
            [string]$compName
        )
        Write-Host "$(Get-Date) Searching for computer ${compName} in the domain"
        $computer = Get-ADComputer -Filter { Name -eq $compName } -ErrorAction SilentlyContinue
        if ($computer)
        {
            Write-Host "$(Get-Date) Removing computer from inside scriptblock ${compName}"
            try
            {
                Remove-ADComputer -Identity $computer -Confirm:$False
            } catch {
                Write-Host "Remove-ADComputer Exception"
                Write-Host "**********"
                Write-Host $_
                Write-Host "**********"
            }
            try
            {
                Remove-ADObject -Identity $computer -Recursive -Confirm:$False
            } catch {
                Write-Host "Remove-ADObject Exception"
                Write-Host "**********"
                Write-Host $_
                Write-Host "**********"
            }
        } else {
            Write-Host "$(Get-Date) Could not find computer ${compName} in the domain"
        }
    } -ArgumentList $compToRemove
    Remove-PSSession -Session $dcSession
} else {
    Write-Host "$(Get-Date) Could not get a valid New-PSSession"
}

# Remove from the Domain
Write-Host "$(Get-Date) Remove from the Domain"

Remove-Computer -Credential $domainAdminCreds -Force -ErrorAction SilentlyContinue

Remove-Computer -ComputerName $computerName -WorkgroupName "Local" -UnjoinDomainCredential $domainAdminCreds -Force -ErrorAction SilentlyContinue
