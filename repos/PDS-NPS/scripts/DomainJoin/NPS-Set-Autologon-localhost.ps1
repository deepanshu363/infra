# PSScriptAnalyzer - ignore creation of a SecureString using plain text for the contents of this script file
#[Diagnostics.CodeAnalysis.SuppressMessageAttribute('PSAvoidUsingConvertToSecureStringWithPlainText')]
#[Diagnostics.CodeAnalysis.SuppressMessageAttribute('PSAvoidUsingPlainTextForPassword')]

param (
    [Parameter(Mandatory=$false)][string]$computerName="."
)

$MyInvocation.MyCommand.Name

#Stop on first error {Stop|Continue}
$ErrorActionPreference = "Stop"

# The current path of the script.
$scriptPath = split-path -parent $MyInvocation.MyCommand.Definition

$administratorUserName = "Administrator"
if (Test-Path "${scriptPath}\\CDA-RenameComp-${computerName}.ini" -PathType Leaf) {
    $administratorUserName = Get-Content "${scriptPath}\\CDA-RenameComp-${computerName}.ini"
}

Write-Host "$(Get-Date) Ensuring we AutoLogon as $($administratorUserName) if things go sideways after this"
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoAdminLogon /t REG_SZ /d 1 /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoLogonCount /t REG_DWORD /d 432 /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultDomainName /t REG_SZ /d $computerName /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultUserName /t REG_SZ /d $administratorUserName /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultPassword /t REG_SZ /d Welcome2mcafee /f