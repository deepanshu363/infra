# This script will run on client machines that will have the programs to be debugged

param (
    [Parameter(mandatory=$true)][String] $podNumber,  # XXX format POD number
    [Parameter(mandatory=$true)][String] $portNumber  # Port number of the client machine
)

$controllerHost = $podNumber+"CTRL"
Write-Host $controllerHost

$controllerIP = Get-NetIPConfiguration -ComputerName $controllerHost | Where-Object InterfaceDescription -match "Intel" | Select -ExpandProperty IPv4Address |% {$_.IPAddress}
Write-Host $controllerIP

bcdedit /debug on
bcdedit /dbgsettings net hostip:$controllerIP port:$portNumber key:1.2.3.4
$bp = Get-NetAdapterHardwareInfo -Name Ethernet1 | select Busnumber, Devicenumber, Functionnumber

if ($bp) { 
    $values = $bp.Busnumber.ToString()+"."+$bp.Devicenumber.ToString()+"."+$bp.Functionnumber.ToString()
    bcdedit /set "{dbgsettings}" busparams $values
}
else {
    Write-Host "Network Adapter - not found."
}