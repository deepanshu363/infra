param (
    [Parameter(Mandatory=$true)]
    [string]$Protocol,

    [Parameter(Mandatory=$true)]
    [string]$NicMacAddress
)

if($Protocol -eq "ipv4") {
    $ComponentID = "ms_tcpip"
} elseif ($Protocol -eq "ipv6") {
    $ComponentID = "ms_tcpip6"
} else {
    Write-Output "Unrecognized protocol parameter: $Protocol"
    exit 1
}

$adapter = Get-NetAdapter | Where-Object { $_.MacAddress -eq $NicMacAddress }
if ($null -ne $adapter) {
    Write-Output "Disabling $ComponentID on adapter with MAC address $NicMacAddress"
    Disable-NetAdapterBinding -Name $adapter.Name -ComponentID $ComponentID
} else {
    Write-Output "No adapter found with MAC address $NicMacAddress"
    exit 1
}