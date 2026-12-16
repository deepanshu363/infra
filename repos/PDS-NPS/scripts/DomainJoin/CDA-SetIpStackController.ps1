# 1. Fetch all active physical adapters sorted by Index (GCP)
$adapters = Get-NetAdapter -Physical | Sort-Object InterfaceIndex
Write-Output "List of network Adpaters:"
$adapters

if ($adapters.Count -eq 0) {
    Write-Error "No physical network adapters found."
    exit 1
}

# 2. Handle First NIC (Index 0) - Always enable IPv6
$firstNic = $adapters[0]
Write-Output "Processing First NIC: $($firstNic.Name) (Index: $($firstNic.InterfaceIndex))"
Write-Output "Action: Enabling IPv6 (ms_tcpip6)"

Enable-NetAdapterBinding -Name $firstNic.Name -ComponentID "ms_tcpip6" -Confirm:$false
Write-Output "Success for NIC 0."

# We don't have a second nic anyore
# # 3. Handle Second NIC (Index 1) - If it exists, disable IPv4
# if ($adapters.Count -gt 1) {
#     $secondNic = $adapters[1]
#     Write-Output "Processing Second NIC: $($secondNic.Name) (Index: $($secondNic.InterfaceIndex))"
#     Write-Output "Action: Disabling IPv4 (ms_tcpip)"
#
#     Disable-NetAdapterBinding -Name $secondNic.Name -ComponentID "ms_tcpip" -Confirm:$false
#     Write-Output "Success for NIC 1."
# } else {
#     Write-Output "Only one NIC detected. Exiting as requested."
# }

exit 0