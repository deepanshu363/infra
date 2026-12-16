# This script moves a list of computers to a new Organisational Unit in the Domain Controller

param (
    [string] $computerNames,
    [string] $newOU,
    [string] $domain,
    [string] $user,
    [string] $pass
)

# Validate parameters
if ([string]::IsNullOrEmpty($computerNames)) {
    Write-Host "Parameter computerNames is null or empty. Computers will not be moved."
    exit 1;
}

if ([string]::IsNullOrEmpty($newOU)) {
    Write-Host "Parameter newOU is null or empty. Computers will not be moved."
    exit 1;
}

if ([string]::IsNullOrEmpty($user)) {
    Write-Host "Parameter user is null or empty. Computers will not be moved."
    exit 1;
}

if ([string]::IsNullOrEmpty($pass)) {
    Write-Host "Parameter pass is null or empty. Computers will not be moved."
    exit 1;
}

# Convert to a PowerShell string array
$compArray = $computerNames | ConvertFrom-Json

# Create DC session
$dcAdmin = "$domain\$user"
$dcPass = ConvertTo-SecureString $pass -AsPlainText -Force
$dcCreds = New-Object System.Management.Automation.PSCredential($dcAdmin, $dcPass)
$dcFqdn = "cda-dc01.cda.bea.lab"
$dcSession = New-PSSession -ComputerName $dcFqdn -Authentication Kerberos -Credential $dcCreds -Verbose

if ($dcSession) {
    $error_res = Invoke-Command -Session $dcSession -ScriptBlock {
        param (
            [string[]]$compNames,
            [string]$target
        )

        Write-Host "`nNumber of computers to move to $target : $($compNames.Count)"

        $hasError = $false

        foreach ($compName in $compNames) {
            Write-Host "`nUpdating target path for $compName to $target"
            Get-ADComputer $compName | Move-ADObject -TargetPath $target

            $dn = Get-ADComputer $compName | Select-Object DistinguishedName
            $name = $dn."DistinguishedName"
            $expectedName = "CN=$compName,$target"
            if ($name -ne $expectedName) {
                Write-Host "`nError: Machine $compName - DistinguishedName: $name is not the expected value: $expectedName"
                $hasError = $true
            }
            else {
                Write-Host "`nTarget path for $compName updated to $target"
            }
        }
        return $hasError
    } -ArgumentList $compArray, $newOU

    Remove-PSSession -Session $dcSession

    if ($error_res -eq $true) {
        Write-Host "`nMove OU failed"
        exit 1
    }
}
else {
    Write-Host "DC session failed with $dcFqdn. Computer will not be moved"
    exit 1
}
