# This script will run the domain hardening scripts on the AD server in the pod
# The hardening scripts are found here: https://github.com/nsacyber/Windows-Secure-Host-Baseline/archive/master.zip
# There is a local copy of the zip file contents located here: \\cdafilesrv001.beaeng.mfeeng.org\SharedData\Windows-Secure-Host-Baseline

param (
    [Parameter(mandatory=$true)][String] $controller  # Name of the controller
)

function ControllerCommand {
    param ( 
        $action, 
        [String] $url, 
        [Parameter(Mandatory=$false)][string] $body,
        [Int32] $timeout = 60
    )

    try 
    {
        if( $PSBoundParameters.ContainsKey('body')) {
            Invoke-RestMethod -Uri $url -Method $action -TimeoutSec $timeout -Body $body
        } else {
            Invoke-RestMethod -Uri $url -Method $action 
        }
    } 
    catch 
    { 
        Write-Host $_ 
        0
    }

}

$ctrlUrl = "http://" + $controller + ":7071/v1"
$hardeningFolder = "Windows-Secure-Host-Baseline"
$hardeningSourceEscaped = "\\\\cdafilesrv001.beaeng.mfeeng.org\\SharedData\\$hardeningFolder"
$hardeningLocalEscaped = "c:\\automation\\$hardeningFolder"

# Get domain info
$result = ControllerCommand -action GET -url ($ctrlUrl + "/PodInfo/GetActiveDirectoryDomainName")
$server = ($result.ActiveDirectoryDomainNames | Get-Member -MemberType NoteProperty).Name
$domain = $result.ActiveDirectoryDomainNames.$server

# Set Proxy info on the AD server
#  1. Export settings from the controller
#  2. Copy the settings to the AD server
#  3. Import the settings

$regFile = "c:\automation\internetsettings.reg"
$regFileEscaped = $regFile.Replace( "\", "\\")

# 1. Export settings from the controller
"Export Proxy Settings"
$urlParams = "hostName=" + $controller + "&prependCmd=true"
$urlBody = "{ ""command"": ""reg export \""HKCU\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Internet Settings\"" $regFileEscaped /y"" }" 
$response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody 

# 2. Copy the settings file to the AD server
"Copy Proxy Settings to AD Server"
$urlParams = "hostName=" + $server + "&prependCmd=true"
$urlBody = "{ ""sourceFile"": ""$regFileEscaped"", ""destinationFile"": ""$regFileEscaped"" }" 
$respnse = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/UploadFile?" + $urlParams ) -body $urlBody

# 3. Import the settings
"Set Proxy on AD Server"
$urlParams = "hostName=" + $server + "&prependCmd=true"
$urlBody = "{ ""command"": ""reg import $regFileEscaped"" }" 
$response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody 


# Copy the hardening code to the AD server
#  1. Copy hardening scripts to controller
#  2. Copy hardening scripts to AD server
"Copy Hardening Scripts to AD Server"

# 1. Copy hardening scripts to controller
$urlParams = "hostName=" + $controller + "&prependCmd=true"
$urlBody = "{ ""command"": ""robocopy /s /NFL /NDL /NJH /NJS /NC /NS /NP $hardeningSourceEscaped $hardeningLocalEscaped"" }" 
$response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody

# 2. Copy hardening scripts to AD server
$urlParams = "hostName=" + $server + "&prependCmd=true"
$urlBody = "{ ""sourceDir"": ""$hardeningLocalEscaped"", ""destinationDir"": ""$hardeningLocalEscaped"" }" 
$response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/UploadDirectory?" + $urlParams ) -body $urlBody

# Run the hardening script
#  1. Unlock source files
#  2. Run the script
"Hardening the AD Server"

# 1. Unlock source files
$urlParams = "hostName=" + $server + "&prependCmd=true"
$urlBody = "{ ""command"": ""powershell -command \""Get-ChildItem -Path '$hardeningLocalEscaped' -Recurse -Include '*.ps1','*.psm1' | Unblock-File -Verbose\"" "" }" 
$response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody

# 2. Run the script
$urlParams = "hostName=" + $server + "&prependCmd=true"
$urlBody = "{ ""command"": ""powershell -command \""Import-Module -Name $hardeningLocalEscaped\\Scripts\\GroupPolicy.psm1; Invoke-ApplySecureHostBaseline -Path '$hardeningLocalEscaped' -PolicyNames 'Adobe Reader','AppLocker','Certificates','Chrome','Internet Explorer','Office 2013','Office 2016','Windows','Windows Firewall'\"" "" }" 
$response = ControllerCommand -action POST -url ($ctrlUrl + "/Remoting/Execute?" + $urlParams ) -body $urlBody

"Domain Hardening Complete"
