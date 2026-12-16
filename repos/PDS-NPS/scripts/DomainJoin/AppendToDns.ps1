param (
    [Parameter(Mandatory=$false)][string]$dnsIP
)

Write-Host "IP of DC = " $dnsIP
Write-Host
$theNics = Get-WmiObject Win32_NetworkAdapterConfiguration -filter "ipenabled = 'true'"
if($theNics -is [array]) {
    $theNic = $theNics[0]
    Write-Host "Found multiple NICs, just update the DNS order for just the first NIC"
} else {
    $theNic = $theNics
}
$oldDnsOrder = $theNic.DNSServerSearchOrder
Write-Host "Old DNS Order = " $oldDnsOrder
$newOrder = $dnsIP + " " + $oldDnsOrder
if($oldDnsOrder -like $dnsIP)
{
    Write-Host "DNS Search Order is already set"
}
else
{
    Write-Host "Setting DNS Search Order"
    $theNic.SetDNSServerSearchOrder($newOrder.Split(" "))
}

$theNicsNow = Get-WmiObject Win32_NetworkAdapterConfiguration -filter "ipenabled = 'true'"
if($theNicsNow -is [array]) {
    $theNic = $theNicsNow[0]
    Write-Host "Found multiple NICs, get the DNS order for just the first NIC"
} else {
    $theNic = $theNicsNow
}
$newDnsOrder = $theNic.DNSServerSearchOrder
Write-Host "New DNS Order = " $newDnsOrder
ipconfig /flushdns
