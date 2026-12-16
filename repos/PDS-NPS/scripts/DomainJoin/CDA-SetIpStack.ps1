param (
    [string]$Protocol
)

# Validate the protocol paramater
if ($Protocol -ne "IPv4" -and $Protocol -ne "IPv6" -and $Protocol -ne "Dual_Stack") {
    Write-Error "Invalid protocol specified. Use 'IPv4', 'IPv6' or 'Dual_Stack'."
    exit 1
}

Write-Output "Setting registry for $Protocol..."
#REG ADD HKLM\SYSTEM\CurrentControlSet\Services\Tcpip6\Parameters /v DisabledComponents /t REG_DWORD /d 32 /f
if($Protocol -eq "IPv4") {
    REG ADD HKLM\SYSTEM\CurrentControlSet\Services\Tcpip6\Parameters /v DisabledComponents /t REG_DWORD /d 17 /f
    $ComponentID = "ms_tcpip6"
} elseif ($Protocol -eq "IPv6") {
    REG ADD HKLM\SYSTEM\CurrentControlSet\Services\Tcpip6\Parameters /v DisabledComponents /t REG_DWORD /d 0 /f
    $ComponentID = "ms_tcpip"
} elseif ($Protocol -eq "Dual_Stack") {
    REG ADD HKLM\SYSTEM\CurrentControlSet\Services\Tcpip6\Parameters /v DisabledComponents /t REG_DWORD /d 32 /f
    exit
}

$networkAdapters = Get-NetAdapter

foreach ($adapter in $networkAdapters) {
    Disable-NetAdapterBinding -Name $adapter.Name -ComponentID $ComponentID
    Write-Output "Disabled $Protocol on adapter: $($adapter.Name)"
}

Write-Output "Machine successfully configured for $Protocol."