# This script will add all the client machines in the pod to the local AD server domain
# By default clients that have the same OS as the AD server will not be added
# The pod must contain a local AD server

param (
    [Parameter(mandatory=$true)][String] $controller, # Name of the controller
    [Switch] $includeServerOS  # If present then the client that matches the OS of the AD server will be included in the list of machines to process
)

function ControllerCommand {
    param ( 
        $action, 
        [String] $url, 
        [Parameter(Mandatory=$false)][string] $body,
        [Int32] $timeout = 60
    )

    try {
        if( $PSBoundParameters.ContainsKey('body')) {
            Invoke-RestMethod -Uri $url -Method $action -TimeoutSec $timeout -Body $body
        } else {
            Invoke-RestMethod -Uri $url -Method $action 
        }
    }
    catch { 0 }

}

function GetStartTime() {
    param( [String] $machineName)

    $urlBody = "{ ""command"": ""wmic path Win32_OperatingSystem get LastBootUpTime"" }"  
    $response = ControllerCommand -action POST -url ("http://" + $controller + ":7071/v1/Remoting/Execute?hostName=" + $machineName + "&prependCmd=true") -timeout 10 -body $urlBody
    (($response.stdOut -split '\s+')[1] -split '\.')[0]
}

$ctrlUrl = "http://" + $controller + ":7071/v1"

# Get domain info
$result = ControllerCommand -action GET -url ($ctrlUrl + "/PodInfo/GetActiveDirectoryDomainName")
$server = ($result.ActiveDirectoryDomainNames | Get-Member -MemberType NoteProperty).Name
$domain = $result.ActiveDirectoryDomainNames.$server
$serverIP = ''
$serverOS = ''

# Credentials
$cdaPassword = [System.Text.Encoding]::Unicode.GetString([System.Convert]::FromBase64String("cABsAGUAYQBzAGUA"))
$cdaCred = New-Object System.Management.Automation.PSCredential ('cda\addme', (ConvertTo-SecureString $cdaPassword -AsPlainText -Force))
$adUsername = "Administrator"
$adPassword = [System.Text.Encoding]::Unicode.GetString([System.Convert]::FromBase64String("VwBlAGwAYwBvAG0AZQAyAG0AYwBhAGYAZQBlAA=="))
$adCred = New-Object System.Management.Automation.PSCredential ("$domain\$adUsername", (ConvertTo-SecureString $adPassword -AsPlainText -Force))

# Get info about the clients
$allClients = ControllerCommand -action GET -url ($ctrlUrl + "/PodInfo/GetClients")
$machines = @()

# Loop over machines to get AD server info
# I know it is ineffient to loop over all the machines twice but we need to do the 
# first the first pass to get the server OS because that is used in the second pass
foreach( $client in $allClients) {
    if( $client.hostName -eq $server ) {
        $serverIP = $client.ipAddress
        $serverOS = $client.hostName.Substring(0,7)
        break
    } 
}

# Loop over machines again to build valid client list of Windows OSes
# Curently there is an issue in CDA that all machines cloned from the same image have the same SID
# This means we can not join client machines with the same OS as the AD server to the local domain
# By default we skip these clients unless the command line switch is set to include them.
foreach( $client in $allClients) {
    if( $client.osType -eq 'WINDOWS') {
        if( $includeServerOS.IsPresent) {
            if( $client.hostName -ne $server) {
                $machines+= $client.hostName
            }
        } else {
            $clientOS = $client.hostName.Substring(0,7)
            if( $client.hostName -ne $server -and $clientOS -ne $serverOS ) {
                $machines+= $client.hostName
            }
        } 
    }
}

$startTimes = @{}

foreach( $machine in $machines) {

    $urlParams = "hostName=" + $machine + "&prependCmd=true"

    "== Rehoming $machine "
    $password = ConvertTo-SecureString 'Welcome2mcafee' -AsPlainText -Force
    $localCred = New-Object System.Management.Automation.PSCredential ("$machine\Administrator", $password)

    # Export proxy settings
    "   -- Export Proxy Settings"
    $urlBody = "{ ""command"": ""reg export \""HKCU\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Internet Settings\"" c:\\automation\\internetsettings.reg /y"" }" 
    $response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody 

    # Remove from domain
    "   -- Remove From CDA Domain"
    $response = Remove-Computer -ComputerName $machine -LocalCredential $adCred -UnJoinDomainCredential $cdaCred -WorkgroupName $server.Substring(0,3) -Force

    # Set DNS
    "   -- Set DNS"
    $NICs = Get-WMIObject Win32_NetworkAdapterConfiguration -ComputerName $machine -Credential $localCred | where {$_.IPEnabled -eq "TRUE"}
    foreach( $NIC in $NICs) {
        $DNSServer = $serverIP
        $response = $NIC.SetDNSServerSearchOrder($DNSServer)
        $response = $NIC.SetDynamicDNSRegistration("TRUE")
    }

    # Set Autologin
    "   -- Set Autologin"
    $bodyFormat = "{{ ""command"": ""reg add \""HKLM\\SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion\\Winlogon\"" /f /v \""{0}\"" /d \""{1}\"" /t REG_SZ "" }}" 
    $urlBody = $bodyFormat -f  "DefaultDomainName", $domain
    $response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody
    $urlBody = $bodyFormat -f  "DefaultUserName", $adUsername
    $response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody
    $urlBody = $bodyFormat -f  "DefaultPassword", $adPassword
    $response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody

    # Get machine start time
    $startTimes[$machine] = GetStartTime -machineName $machine

    # Add To Local Domain
    "   -- Add To Local Domain"
    $response = Add-Computer -ComputerName $machine -DomainName $domain -Credential $adCred -LocalCredential $localCred -restart -force
    "   -- Rebooting..."

}
 
# Once machine has restarted import the proxy settings
foreach( $machine in $machines) {

    # Loop over machines making sure NRA is restarted
    $urlParams = "hostName=" + $machine + "&prependCmd=true"
    $urlBody =   "{ ""command"": ""whoami"" }" 

    "== Setting Proxy on $machine "
    while( $true ) {
        "   -- Waiting for reboot to complete..."
        $response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody -timeout 10
        if( $response -ne 0) {
            #check if machine rebooted
            $startTime = GetStartTime -machineName $machine
            if( $startTime -gt $startTimes[$machine]) {
                # Import Proxy 
                "   -- Proxy Set"
                $urlBody = "{ ""command"": ""reg import c:\\automation\\internetsettings.reg"" }" 
                $response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody 
                break
            }
        }
    }   
}   

"== Rehoming Completed"
