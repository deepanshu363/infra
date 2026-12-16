param (
    [Parameter(Mandatory=$true)][string]$computerName
)

$ErrorActionPreference = "Stop"

$scriptPath = split-path -parent $MyInvocation.MyCommand.Definition

$administratorUserName = "Administrator"
if (Test-Path "${scriptPath}\\CDA-AutoLogon-${computerName}.ini" -PathType Leaf) {
    $administratorUserName = Get-Content "${scriptPath}\\CDA-AutoLogon-${computerName}.ini"
}

Write-Host "$(Get-Date) Ensuring we AutoLogon if things go sideways after this"
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoAdminLogon /t REG_SZ /d 1 /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v AutoLogonCount /t REG_DWORD /d 432 /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultDomainName /t REG_SZ /d "." /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultUserName /t REG_SZ /d $administratorUserName /f
reg add "HKLM\Software\Microsoft\Windows NT\CurrentVersion\Winlogon" /v DefaultPassword /t REG_SZ /d Welcome2mcafee /f
