# PSScriptAnalyzer - ignore creation of a SecureString using plain text for the contents of this script file
#[Diagnostics.CodeAnalysis.SuppressMessageAttribute('PSAvoidUsingConvertToSecureStringWithPlainText')]
#[Diagnostics.CodeAnalysis.SuppressMessageAttribute('PSAvoidUsingPlainTextForPassword')]

param (
    [Parameter(Mandatory=$true)][string]$domainName,
    [Parameter(Mandatory=$true)][string]$podNumber
)
#Stop on first error {Stop|Continue}
$ErrorActionPreference = "Continue"

if($podNumber -like "cda" -or $podNumber -like "stage" -or $podNumber -like "prod" -or $podNumber.Length -lt 3) {
    Write-Host "Pod number was ${podNumber} and that is scary. Bail out early"
    Exit 1
}

# New Computer Name
$domainAdmin = "$domainName\addme"
$domainPass = ConvertTo-SecureString "please" -AsPlainText -Force
$domainControllerFqdn = "cda-dc01.cda.bea.lab"

Write-Host "$(Get-Date) domainControllerFqdn = ${domainControllerFqdn}"

$domainAdminCreds = New-Object System.Management.Automation.PSCredential($domainAdmin, $domainPass)

Write-Host "$(Get-Date) podNumber = ${podNumber}"

$dcSession = New-PSSession -ComputerName $domainControllerFqdn -Authentication Kerberos -Credential $domainAdminCreds -Verbose
# Remove from Active Directory (AUTOMATIOO-8301)
Write-Host "$(Get-Date) Remove from Active Directory ${domainControllerFqdn}"
if($dcSession)
{
    Invoke-Command -Session $dcSession -ScriptBlock {
        param (
            [string]$podNum
        )

        $filterString = "Name -like '$($podNum)*'"
        try
        {
            Write-Host "$(Get-Date) Searching for computers starting with ${podNum} in the domain using filterString ${filterString}"
            [array]$scope = Get-ADComputer -Filter $filterString

            Write-Host "$(Get-Date) Found $($scope.Count) computers in the domain"
            $scope | Remove-ADComputer -Confirm:$false -ErrorAction Continue

            [array]$scope = Get-ADComputer -Filter $filterString

            if($scope.count -ge 1) {
                Write-Host "$(Get-Date) Some systems are still remaining. Count $($scope.Count)"
                throw "$(Get-Date) $($scope.Count) systems remaining. Failed to remove!"
            } else {
                Write-Host "$(Get-Date) All systems removed!"
                Exit 0
            }
        } catch {
            Write-Host "NPS-RemoveAllComputers Exception"
            Write-Host "**********"
            Write-Host $_
            Write-Host "**********"
        }
    } -ArgumentList $podNumber
    Remove-PSSession -Session $dcSession
} else {
    Write-Host "$(Get-Date) Could not get a valid New-PSSession"
}
