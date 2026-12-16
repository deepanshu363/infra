
$rootDir = Split-Path -Parent -Path $MyInvocation.MyCommand.Definition

function logWithTimestamp {
    foreach ($i in $input){
        "$(Get-Date): $i"
    }
}

function callRenameCompWithTimeStamp()
{
    param (
        [Parameter(Mandatory=$true)][string]$computerName,
        [Parameter(Mandatory=$true)][string]$userName
    )

    $res = &"$rootDir\CDA-RenameComp.ps1" $computerName $userName
    Write-Host $res
    $res | logWithTimestamp |Out-File "$rootDir\RenameComp.log"
}



function callRemoveComputerWithTimeStamp()
{
    param (
        [Parameter(Mandatory=$true)][string]$domainName,
        [Parameter(Mandatory=$false)][string]$computerName
    )
    $res = &"$rootDir\CDA-RemoveComputer.ps1" $domainName $computerName
    Write-Host $res
    $res | logWithTimestamp | Out-File "$rootDir\RemoveComputer.log"
}



function callDomainJoinWithTimeStamp()
{
    param (
        [Parameter(Mandatory=$true)][string]$computerName,
        [Parameter(Mandatory=$true)][string]$domainName,
        [Parameter(Mandatory=$true)][string]$domainUsername,
        [Parameter(Mandatory=$true)][string]$domainPassword
    )
    $res = &"$rootDir\CDA-DomainJoin.ps1" $computerName $domainName $domainUsername $domainPassword
    Write-Host $res
    $res | logWithTimestamp | Out-File "$rootDir\DomainJoin.log"
}