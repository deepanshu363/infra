<#
.SYNOPSIS
Process, register and test SUVP update files.
.DESCRIPTION
This script processes SUVP downloads. Depending on the parameter specified the script can perform multiple operations:
- Sort the MSU files into folders based on the OS they are to be installed on
- Upload the files to cache
- Update BSTAR with the NEW SUVP build
- Run a config to test the SUVP files and delete bad files from cache
- Check the test results of a test run
- Update MS Teams with a list of good and bad files that are now available
.PARAMETER downloadRoot
UNC of the download MSU files and Excel manifest file. REQUIRED
.PARAMETER version
Version of this SUVP update. Format: 0.0.0.YYYY.MMDDHH. 
.PARAMETER bstarServer
Name of the BSTAR server to add the SUVP verison to.Server name only and should not be a URL. No update occurs if omitted.
.PARAMETER cacheServer
The cache server to copy SUVP files to. No copy occurs if omitted.
.PARAMETER InformUsers
Post a message to MS Teams that new SUVP files are available. No message posted if omitted.
.PARAMETER InstallSFTP
Install the SFTP module for copying files to cache
.PARAMETER podNum
The pod number to check for SUVP install results. If provided then a test run will not occur. If omitted a test run will occur.
.PARAMETER cdaOnCdaConfigId
The CDA on CDA pod to create for testing. This will be created in prod. Default if omitted 22320.
.PARAMETER runTestConfigId
The test config that will be run in the CDA on CDA pod.Default if omitted 10804
#>


Param(
  [Parameter( 
    Mandatory=$true,
    HelpMessage="Path to folder containing the MSU files and the Excel manifest file")]
  [string] $downloadRoot,
  [Parameter( 
    Mandatory=$true,
    HelpMessage="Version of this SUVP update. Format: 0.0.0.YYYY.MMDDHH. If omitted then current date/time is used to build the version number.")]
  [string] $version,
  [Parameter( 
    Mandatory=$true,
    HelpMessage="Specifies the environment. No update occurs if omitted.")]
    [ValidateSet("CDA-PROD", "CDA-STAGE")]
  [string] $env,
  [Parameter( 
    Mandatory=$false,
    HelpMessage="Post a message to MS Teams that new SUVP files are available.")]
  [switch] $InformUsers,
  [Parameter( 
    Mandatory=$false,
    HelpMessage="Install the SFTP module for copying files to cache.")]
  [switch] $InstallSFTP,
  [Parameter( 
    Mandatory=$false,
    HelpMessage="Pod number to check for SUVP install results. If provided then a test run will not occur. If omitted a test run will occur.")]
  [string] $podNum,
  [Parameter( 
    Mandatory=$true,
    HelpMessage="If omitted a test run will not occur.")]
  [string] $SFTPPass
  )

Remove-Variable bstarServer, cacheServer -ErrorAction SilentlyContinue

if ($env -eq "CDA-PROD") 
    {
        $bstarServer = "cdabstarprod1.beaeng.mfeeng.org"
        $cacheServer = "10.17.178.32"
        Remove-Variable cdaOnCdaConfigId, runTestConfigId -ErrorAction SilentlyContinue
    }
    else 
    {
        $bstarServer = "cdabstarstage1.beaeng.mfeeng.org"
        $cacheServer = "10.17.176.32"
        $cdaOnCdaConfigId = 22320
        $runTestConfigId = 10804
        $podNum = $null
    }

Write-Host "INFO: Running on $($env) -bstar machine $($bstarServer) -cache machine $($cacheServer)" -ForegroundColor Green    

$pass = ConvertTo-SecureString $SFTPPass -AsPlainText -Force
$credentials =  New-Object System.Management.Automation.PSCredential ("jmsadmin@cda", $pass)

# Make sure the PSGSuite module is installed to send notification

    if( (Get-Module -ListAvailable PSGSuite).length -eq 0) {
        Write-Host -ForegroundColor Red "You do not have PSGSuite module installed."

	    Write-Host -ForegroundColor Green "PSGSuite is getting downloaded please hold"

        Install-Module -Name PSGSuite -Force

    }


########################################################
# Calls ePortal API createPod to create a pod 
# Loops until the pod is available.
########################################################
function Start-Lease {
    param($configId, $ePortal, $credentials)

    $url = "https://" + $ePortal + "/Services/Provisioning/CDAAPI/"
    $headers = New-Object "System.Collections.Generic.Dictionary[[String],[String]]"
    $payload = "{""Execute_Inputs"":{""Type"":""LEASE""},""Config_Id"":" + $configId + "}"  
    $uri = $url + "createPod"
    $timeOut = 180

    Try{
        $headers.Add("Content-Type","application/json") 
        
        $resp = Invoke-WebRequest -Method 'Post' -Uri $uri -Credential $credentials -Body $payload -Headers $headers      

        if($resp.StatusCode -eq 202){
            $jsonObj = ConvertFrom-Json $([String]::new($resp.Content))
            $jobGuid = $jsonObj.Content.JobGuid
            if($jobGuid.Length -gt 0){
                $uri = $url + "getJobStatus/" + $jobGuid
                $resp = Invoke-WebRequest -Method 'Get' -Uri $uri -Credential $credentials -Headers $headers
                if($resp.StatusCode -eq 200){
                    $jsonObj = ConvertFrom-Json $([String]::new($resp.Content))
                    $count = 1
                    while ($jsonObj.Content.Job_Status -ne "COMPLETED" -and $jsonObj.Content.Job_Status -ne "COMPLETED_WITH_ERROR" -and $count -lt $timeOut) {
                        Write-Host "$($count) :  Waiting for job $($jobGuid) to complete, current state $($jsonObj.Content.State_Description).  Sleeping for one minute"
                        Start-Sleep -s 60
                        $count += 1
                        $resp = Invoke-WebRequest -Method 'Get' -Uri $uri -Credential $credentials -Headers $headers
                        $jsonObj = ConvertFrom-Json $([String]::new($resp.Content))
                        if($jsonObj.Content.Job_Status -eq "CANCELLED" -or $jsonObj.Content.Job_Status -eq "TIMEDOUT"){
                            Write-Host -ForegroundColor Red "Failed to build POD $($jsonObj.Content.Pod_Number).  Status was $($jsonObj.Content.Job_Status)."
                            exit
                        }            
                    }
                    if($jsonObj.Content.Job_Status -eq "COMPLETED" -or $jsonObj.Content.Job_Status -eq "COMPLETED_WITH_ERROR"){
                        return $jsonObj.Content.Pod_Number
                    } else{
                        return $null
                    }
                }
            } else{
                Write-Host -ForegroundColor Red "Failed to retrieve the Job GUID"
                exit
            }
        } else{
            Write-Host -ForegroundColor Red "Failed to create pod"
            exit
        }
    } Catch{
        Write-Host -ForegroundColor Red "Failed to create pod due to an exception"
        exit
    }
}

########################################################
# This is needed to trust an untrusted cert
########################################################
add-type -TypeDefinition @"
    using System.Net;
    using System.Security.Cryptography.X509Certificates;
    public class TrustAllCertsPolicy : ICertificatePolicy {
        public bool CheckValidationResult(
            ServicePoint srvPoint, X509Certificate certificate,
            WebRequest request, int certificateProblem) {
            return true;
        }
    }
"@
[System.Net.ServicePointManager]::CertificatePolicy = New-Object TrustAllCertsPolicy
[System.Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

# Make sure Excel is installed
try {
    $null = New-Object -ComObject Excel.Application
} 
catch {
    Write-Host -ForegroundColor Red "Excel not found."
    "To process SUVP Microsoft Excel must be installed on this machine."
    exit
}

# Install SFTP module if requested
if( $InstallSFTP.IsPresent) {
    Install-Module -Name Posh-SSH -RequiredVersion 2.3
    exit
}

if( $downloadRoot.length -eq 0) {
    "ERROR: Missing param. You must specify <downloadRoot>"
    exit
}

if( $version.length -eq 0) {
    "ERROR: Missing param. You must specify <version>"
    exit
}
$null = $cacheServer.TrimEnd( "\")


# Make sure the SFTP module is installed if file copies are needed

    if( (Get-Module -ListAvailable Posh-SSH).length -eq 0) {
        Write-Host -ForegroundColor Red "You do not have POSH-SSH installed."
        "To install it run this script with the InstallSFTP command line switch"
        "   SortSUVP.ps1 -InstallSFTP"
        exit
    }

    $cred = New-Object System.Management.Automation.PSCredential ("root", $pass)
    $sftpSession = New-SFTPSession -ComputerName $cacheServer -Credential $cred -AcceptKey -Port 22
    $sftpSessionId = $sftpSession.SessionId


$ePortalCred = $null
if( !$podNum) {
    $ePortalCred =  New-Object System.Management.Automation.PSCredential ("jmsadmin@cda", $pass)
}



$SortedFolder = "$downloadRoot\" + $version 
$remotePath = "/Artifacts/SUVP/" + ($version -replace '\.', '/')

# Changing an OS version to XXX will cause it to be skipped
$OSMapping = [ordered] @{
    "Windows 10 Version TH1" = "WIN10TH1"
	"Windows 10 Version 21H1" = "WIN1021H1"
	"Windows 10 Version 21H2" = "WIN1021H2"
	"Windows 10 Version 22H2" = "WIN1022H2"
    "Windows 10 Version 20H2" = "WIN1020H2"
    "Windows 10 Version 2004" = "WIN1020H1"
    "Windows 10 Version 1909" = "WIN1019H2"
    "Windows 10 Version 1903" = "WIN1019H1" 
    "Windows 10 Version 1809" = "WIN10RS5"
    "Windows 10 Version 1803" = "WIN10RS4"
    "Windows 10 Version 1709" = "WIN10RS3"
    "Windows 10 Version 1703" = "XXX"
    "Windows 10 Version 1607" = "WIN10RS"
    "Windows 10 RTM" = "WIN10"
	"Windows 11 21H1" = "WIN11"
	"Windows 11 22H2" = "WIN1122H2"
	"Windows 11 23H2" = "WIN1123H2"
    "Windows Server 2016 Nano or Core" = "WIN2K16CORE"
    "Windows Server 2016 RTM" = "WIN2K16"
    "Windows Server 2012 R2" = "WIN2K12R2"
    "Windows Server 2012" = "WIN2K12"
    "Windows Server 2008 R2" = "WIN2K8R2"
    "Windows Server 2008" = "WIN2K8"
	"Windows Server 2019 RTM" = "WIN2K19"
    "Windows Server 2019" = "WIN2K19"
	"Windows Server 1809" = "WSRV1809"
	"Windows Server 1903" = "WSRV1903"
	"Windows Server 1909" = "WSRV1909"
	"Windows Server 2004" = "WSRV2004"
    "Windows Server 20H2" = "WSRVC20H2"
    "Windows Server 21H1" = "WINSRVC21H1"
	"Windows Server 21H2" = "WINSRVC21H2"
	"Windows Server 2022" = "WIN2K22"
	"Windows Server 23H2" = "WINSRVNEXT"
}

$SUVPFiles = @()
$errorCount = 0
$CDAonCDAPodNum = $null
$TestPodNum = $null

########################################################
# Process Manifest 
########################################################

# Search subfolders for the manifest file. There should only be one .xlsx file.
$manifestFiles = Get-ChildItem -Path $downloadRoot -Filter *.xlsx -Recurse
if( 1 -ne $manifestFiles.Count) {
    if( 0 -eq $manifestFiles.Count) {
        "ERROR: Unable to find manifest file. No .xlsx files found"
    } else {
        "ERROR: Multiple manifest files found. There should only be one .xlsx file"
    }
    exit
}
$manifestFile = $manifestFiles.FullName

# Add Manifest File to list of files to copy
$suvp = New-Object System.Object
$suvp | Add-Member -MemberType NoteProperty -Name "source" -Value $manifestFile
$file = (Get-Item $manifestFile).name
$suvp | Add-Member -MemberType NoteProperty -Name "targetFile" -Value $file
$suvp | Add-Member -MemberType NoteProperty -Name "OS" -Value ""
$suvp | Add-Member -MemberType NoteProperty -Name "Architecture" -Value ""
$suvp | Add-Member -MemberType NoteProperty -Name "KB" -Value ""
$SUVPFiles+= $suvp

$sourceCount = 1
$sourceSize = $file.length
$targetCount = 1
$targerSize = $file.length

# Read the manifest file and loop over updates
$Excel = New-Object -ComObject Excel.Application
$Workbook = $Excel.Workbooks.Open($manifestFile)
$workSheet = $Workbook.Sheets.Item(1)
$rowCount = ($WorkSheet.UsedRange.Rows).count

# Add Update Files to list of files to copy
for($row=2; $row -le $rowCount ; $row++)
{
    $name = $workSheet.cells.item($row,1).Value2 + '-' + $workSheet.cells.item($row,2).Value2
    $os = $workSheet.cells.item($row,3).Value2
    if ($null -ne $workSheet.cells.item($row,4).Value2){
        $notes = $workSheet.cells.item($row,4).Value2  
    } else {
        $notes = ""
    }
    # File
    $search = $name + '*'
    $file = Get-ChildItem -Path $downloadRoot -Filter $search -Recurse
    if( $file.length -gt 0) {

        $sourceCount++
        $sourceSize+= $file.length

        # OS
        $parts = $os -split {$_ -eq ";" -or $_ -eq ","}
        for( $i=0; $i -lt $parts.count; $i++)
        {
            $subparts = $parts[$i] -split ' '
            $bitness = ($name -split '-')[$_.count - 2].Trim().ToUpper()

            $osFolder = ""
            foreach ($itm in $OSMapping.GetEnumerator()) {
                if( $parts[$i] -match $itm.Key) {
                    $osFolder = $itm.Value
                    break
                }
            }

            # Don't process ARM, Azure and OSes we no longer support marked as XXX
            if( $osFolder -ne "XXX" -and $parts[$i] -notlike "*ARM*" -and $parts[$i] -notlike "*Azure*"-and $parts[$i] -notlike "*7*" -and $parts[$i] -notlike "*8.1*") {
                if( $osFolder.length -gt 0) {
                    $source = $file.FullName

                    # Get the KB from the name
                    $x = $file.name -match 'KB[^-]*'
                    $KB = $matches[0]

                    # Get the version from the name
                    $x = $file.name -match '-V.{4}[^\.]*'
                    $KB += $matches[0]

                    $suvp = New-Object System.Object
                    $suvp | Add-Member -MemberType NoteProperty -Name "source" -Value $source
                    if(($null -ne $notes) -and ($notes.Contains("SSU"))){
                        $target = "$osFolder\$bitness\" + "1"+ $file.name
                    } else{
                        $target = "$osFolder\$bitness\" + $file.name
                    }
                    $suvp | Add-Member -MemberType NoteProperty -Name "targetFile" -Value $target
                    $suvp | Add-Member -MemberType NoteProperty -Name "OS" -Value $osFolder
                    $suvp | Add-Member -MemberType NoteProperty -Name "Architecture" -Value $bitness
                    $suvp | Add-Member -MemberType NoteProperty -Name "KB" -Value $KB
                
                    $SUVPFiles+= $suvp

                    $targetCount++
                    $targerSize+= $file.length
                
                } else {
                    "***ERROR Unrecognized OS: " + $parts[$i]
                    $errorCount++
                }
            }
        }
    } else {
        "***ERROR Missing File: $name"
        $errorCount++
    }       
}

$Excel.Workbooks.Close()

# Bail if there were problems with the manifest
if( $errorCount -gt 0) {
    exit
}

# If we are checking a pod for results make a good and bad file list. Otherwise assume all files are good.
$goodSUVPFiles = @()
$badSUVPFiles = @()
if( $podNum.Length -ne 0) {

    Write-Host "Using POD Number $($podNum)"

    $getResultsUrl = "http://" + $podNum + "ctrl.cda.bea.lab:7071/v1/Products/SUVP/GetSuvpResults"
    $suvpResults = Invoke-RestMethod  -Method GET -ContentType "application/json" -Uri $getResultsUrl
    # if we can not get the results then we can not continue
    if($null -eq $suvpResults.SUVP_RESULTS -or $suvpResults.SUVP_RESULTS -eq ""){
        Write-Host -ForegroundColor Red "Unable to read the SUVP results from " + $getResultsUrl + " so we can not continue"
        exit
    }
    $validOnly = $true

    # Parse results making good and bad list
    foreach( $suvp in $SUVPFiles) {
        $kbNoVer = $suvp.KB -split {$_ -eq "-"}
        if($kbNoVer.Length -gt 0) {
            $res = $suvpResults.SUVP_RESULTS | Select-Object -ErrorAction SilentlyContinue -ExpandProperty $suvp.OS | Select-Object -ErrorAction SilentlyContinue -ExpandProperty $suvp.Architecture | Select-Object -ErrorAction SilentlyContinue -ExpandProperty $kbNoVer[0]
            if($res -eq "failed") {
                $badSUVPFiles+= $suvp
            } else {
                $goodSUVPFiles+= $suvp
            }
        }
    }
} else {
    $goodSUVPFiles = $SUVPFiles
}


########################################################
# Build local folder and copy to cache 
########################################################

    # Make the local file structure we need to copy
    foreach( $suvp in $goodSUVPFiles) {
        $file = $SortedFolder + "\" + $suvp.targetFile
        "Copying " + $suvp.source + " ==> " +  $file
        $junk = new-item -force $file
        $junk = copy-item -force $suvp.source $file
    }
 
    New-SFTPItem -SessionId $sftpSessionId -Path $remotePath -ItemType Directory -Recurse

    $folders = Get-ChildItem -path $SortedFolder | Where-Object {$_.Psiscontainer -eq "True"} | Select-Object name
   foreach( $folder in $folders) {
        $tempLocal = $SortedFolder + "\" + $folder.Name
        $tempRemote = $remotePath + "/"+ $folder.Name
        try 
		{
			Set-SFTPFolder -SessionId $sftpSessionId -LocalFolder $tempLocal -RemotePath $tempRemote
			Write-Host "Folder " -NoNewline; Write-Host "$($templocal) " -ForegroundColor Green -NoNewline;Write-Host "transferred to " -NoNewline;Write-Host "$($tempremote)" -ForegroundColor Green
		}
		catch
		{
			Write-Host -ForegroundColor Red "set-SFTPFolder commandlet is no more available in POSH-SSH version 3.0 "
			"To continue exit powershell and delete the powershell module Posh-SSH (C:\Program Files\WindowsPowerShell\Modules) and then run command Install-Module Posh-SSH -RequiredVersion 2.3"
			"https://github.com/darkoperator/Posh-SSH/blob/master/CHANGELOG.md"
		}
		
    }

if ($env -eq "CDA-STAGE")

{

# Try uploading manifest file to Artifactory using - svc-art_cda-bstar@corp.entsec.com
try 
    {
        cd "$($downloadRoot)"
        jf rt u "$($version)\*.xlsx" InteropFileMaster-local/SUVP/ --insecure-tls
    }
catch {
    Write-Host -ForegroundColor Red "Not able to upload, Check access / setup for Artifactory"
    "To process SUVP Artifactory access should be setup on this machine."
    exit
}

}
    Remove-Item -path $SortedFolder -recurse

# If we are doing a test run then we need to get results, rebuild good and bad list, and delete bad files from the cache server
if( !$podNum) {
    # Create BLS Entry
    #$server = "https://$($bstarServer):9099/BASR/v2.0/BLSProxy/Projects/SUVP/Builds"
    #$body = "{ ""Version"": ""$version"", ""Folder"": ""\\\\filemaster.corp.entsec.com\\MIS\\3rdPartyBinsForBls\\SUVP\\$version"" }"
    #Invoke-RestMethod -Method 'Post' -Uri $server -Body $body

    # BAX Job
    $server = "https://$($bstarServer):9100/BAX/v1.0/RunBAX"
    $body = "{ ""ISecgLayer"":[],""OSLayer"":{}, ""Custom"": { ""CommandOptions"":""runwithattr"",	""ProjectName"":""SUVP"", ""Attribute"":""Version=$version"", ""NotifyEportal"":""true"", ""VersionNumber"": ""$version"" } }"
    Invoke-RestMethod -Method 'Put' -Uri $server -Body $body

    # Wait for BAX job to complete
    $server = "https://$($bstarServer):9099/BASR/v2.0/BLSProxy/Projects/SUVP/Builds"
    $response = Invoke-RestMethod -Method 'Get' -Uri $server
    While( $response.Version -ne $version -or ($response.Version -eq $version -and -not ($response -match "BAXRan"))) {
        "Waiting 30 Seconds for BAX job to complete"
        Start-Sleep -s 30

        $response = Invoke-RestMethod -Method 'Get' -Uri $server
    }

    # Do the test run. First create a CDA on CDA pod in prod and then a child pod to run the SUVP files. CDA on CDA pods point to stage BSTAR.
    $CDAonCDAPodNum = Start-Lease -configId $cdaOnCdaConfigId -ePortal "eportal.corp.entsec.com" -credentials $ePortalCred
    if($null -eq $CDAonCDAPodNum){
        Write-Host  -ForegroundColor Red "Failed to create CDA on CDA pod"
        exit
    } else {
		Start-Sleep -s 300 
		Write-Host  -ForegroundColor Red "Sleeping to give time for CDA on CDA services to start" # 5 minutes
        Write-Host "Created CDA on CDA pod " + $CDAonCDAPodNum
        $url = $CDAonCDAPodNum + "cdajmsv2.cda.bea.lab"
        $TestPodNum = Start-Lease -configId $runTestConfigId -ePortal $url -credentials $ePortalCred
        if($null -eq $TestPodNum){
            Write-Host  -ForegroundColor Red "Failed to create pod"
            exit
        }
        Write-Host "Created SUVP test pod " + $TestPodNum
        Write-Host "INFO: SUVP Test Result url - "http://$($TestPodNum)ctrl.cda.bea.lab:7071/v1/Products/SUVP/GetSuvpResults" " -ForegroundColor Green
    }    

    # Get SUVP test results
    $getResultsUrl = "http://" + $TestPodNum + "ctrl.cda.bea.lab:7071/v1/Products/SUVP/GetSuvpResults"
    $suvpResults = Invoke-RestMethod  -Method GET -ContentType "application/json" -Uri $getResultsUrl
    # if we can not get the results then we can not continue
    if($null -eq $suvpResults.SUVP_RESULTS -or $suvpResults.SUVP_RESULTS -eq ""){
        Write-Host -ForegroundColor Red "Unable to read the SUVP results from " + $getResultsUrl + " so we can not continue"
        exit
    }

    # Reset the arrays so we have an updated list of good and bad files
    $goodSUVPFiles = @()
    $badSUVPFiles = @()

    # Populate file lists and remove bad files from, cache
    foreach( $suvp in $SUVPFiles) {
        $kbNoVer = $suvp.KB -split {$_ -eq "-"}
        if($kbNoVer.Length -gt 0) {
            $res = $suvpResults.SUVP_RESULTS | Select-Object -ErrorAction SilentlyContinue -ExpandProperty $suvp.OS | Select-Object -ErrorAction SilentlyContinue -ExpandProperty $suvp.Architecture | Select-Object -ErrorAction SilentlyContinue -ExpandProperty $kbNoVer[0]
            if($res -eq "failed") {
                # Delete the bad file
                $file = $remotePath + "/"+ $suvp.targetFile
                Remove-SFTPItem -SessionId $sftpSessionId -Path $file.replace( '\', '/')
                $badSUVPFiles+= $suvp
            } else {
                $goodSUVPFiles+= $suvp
            }
        }
    }
}


########################################################
# Create and copy log file
########################################################
$goodkbList = @()
$badkbList = @()

# Files that passed
$arr = $goodSUVPFiles | Select-Object -Property OS, Architecture -Unique | Where-Object { $_.OS.length -gt 0 }
foreach( $arrItm in $arr) {
    $arrKb = $goodSUVPFiles | Where-Object { $_.OS -eq $arrItm.OS -and $_.Architecture -eq $arrItm.Architecture } | Select-Object -Property KB 
        
    $tmp = $arrKb | Select-Object -ExpandProperty KB
    $KBs = $tmp -join ', '

    $kb = New-Object System.Object
    $kb | Add-Member -MemberType NoteProperty -Name "OS" -Value $arrItm.OS
    $kb | Add-Member -MemberType NoteProperty -Name "Arch" -Value $arrItm.Architecture
    $kb | Add-Member -MemberType NoteProperty -Name "KBs" -Value $KBs
    $kb | Add-Member -MemberType NoteProperty -Name "SortOrder" -Value $($OSMapping.Values).indexOf($arrItm.OS)
    $goodkbList+= $kb
}

# Files that failed
$arr = $badSUVPFiles | Select-Object -Property OS, Architecture -Unique | Where-Object { $_.OS.length -gt 0 }
foreach( $arrItm in $arr) {
    $arrKb = $badSUVPFiles | Where-Object { $_.OS -eq $arrItm.OS -and $_.Architecture -eq $arrItm.Architecture } | Select-Object -Property KB 
        
    $tmp = $arrKb | Select-Object -ExpandProperty KB
    $KBs = $tmp -join ', '

    $kb = New-Object System.Object
    $kb | Add-Member -MemberType NoteProperty -Name "OS" -Value $arrItm.OS
    $kb | Add-Member -MemberType NoteProperty -Name "Arch" -Value $arrItm.Architecture
    $kb | Add-Member -MemberType NoteProperty -Name "KBs" -Value $KBs
    $kb | Add-Member -MemberType NoteProperty -Name "SortOrder" -Value $($OSMapping.Values).indexOf($arrItm.OS)
    $badkbList+= $kb
}

# Sort the list based on the OSMapping table because Daiker wants to see the OSes in chronological order by client then servers
$goodkbList = $goodkbList | Sort-Object -Property SortOrder, Arch
$badkbList = $badkbList | Sort-Object -Property SortOrder, Arch

# Copy log files to cache

    $file = "$SortedFolder\SUVP_" + $version + "_passed.log"
    $junk = new-item -force $file
    $goodkbList | Select-Object -Property OS,Arch,KBs | Out-File $file
    #$p = Get-Content -Path "$SortedFolder\SUVP_" + $version + "_passed.log"
    Set-SFTPFile -SessionId $sftpSessionId -LocalFile $file -RemotePath $remotePath

    $file = "$SortedFolder\SUVP_" + $version + "_failed.log"
    $junk = new-item -force $file
    $badkbList | Select-Object -Property OS,Arch,KBs | Out-File $file
    #$f = Get-Content -Path "$SortedFolder\SUVP_" + $version + "_failed.log"
    Set-SFTPFile -SessionId $sftpSessionId -LocalFile $file -RemotePath $remotePath

""
"$errorCount Errors Found"
"Source - Files: $sourceCount  Size: " + ($sourceSize / 1GB).ToString("#.##") + " GB"
"Target - Files: $targetCount  Size: " + ($targerSize / 1GB).ToString("#.##") + " GB"


if ($sftpSession = Get-SFTPSession -SessionId $sftpSessionId) {
    $sftpSession.Disconnect()
}
$null = Remove-SftpSession -SftpSession $sftpSession  

########################################################
# Register Version with BStar 
########################################################
if( ($errorCount -eq 0) -and (! $runTestConfigId)) {
    # Create BLS Entry
    #$server = "https://$($bstarServer):9099/BASR/v2.0/BLSProxy/Projects/SUVP/Builds"
    #$body = "{ ""Version"": ""$version"", ""Folder"": ""\\\\filemaster.corp.entsec.com\\MIS\\3rdPartyBinsForBls\\SUVP\\$version"" }"
    #Invoke-RestMethod -Method 'Post' -Uri $server -Body $body

    # BAX Job
    $server = "https://$($bstarServer):9100/BAX/v1.0/RunBAX"
    $body = "{ ""ISecgLayer"":[],""OSLayer"":{}, ""Custom"": { ""CommandOptions"":""runwithattr"",	""ProjectName"":""SUVP"", ""Attribute"":""Version=$version"", ""NotifyEportal"":""true"", ""VersionNumber"": ""$version"" } }"
    Invoke-RestMethod -Method 'Put' -Uri $server -Body $body
    Start-Sleep -Seconds 10
}
if ($errorCount -eq 0) {
Write-Host "INFO: SUVP is pushed into $($env) -bstar machine $($bstarServer) -cache machine $($cacheServer)" -ForegroundColor Yellow

$stagecheck = Invoke-RestMethod -Uri 'https://cdabstarstage1.beaeng.mfeeng.org:9099/BASR/v2.0/BLSProxy/Projects/SUVP/Builds' -Method 'Get'
$prodcheck =  Invoke-RestMethod -Uri 'https://cdabstarprod1.beaeng.mfeeng.org:9099/BASR/v2.0/BLSProxy/Projects/SUVP/Builds' -Method 'Get' 

if ($env -eq "CDA-PROD") 
    
    {
        if ($prodcheck.version -ne $version)
            {
                Write-Host "ERROR: Version not matching in Prod" -ForegroundColor Red 
                $errorCount++ 

            } else {Write-Host "INFO: Version is matching in Prod" -ForegroundColor Green }

    }
}

Write-Host "INFO: SUVP Version available on STAGE - $($stagecheck.version) PRODUCTION - $($prodcheck.version)" -ForegroundColor Green

########################################################
# Post to MS Teams 
########################################################
if( $errorCount -eq 0 -and $InformUsers.IsPresent) {
   
   $facts =  @()
   foreach( $kb in $goodkbList) {
       $name = $kb.OS + " " + $kb.Arch
       $value = $kb.KBs
       $facts += @{name = $name; value = $value}
   }
   $fiction =  @()
   foreach( $kb in $badkbList) {
       $name = $kb.OS + " " + $kb.Arch
       $value = $kb.KBs
       $fiction += @{name = $name; value = $value}
   }

  #$goodSUVP= $goodkbList | select-object "OS","Arch","KBs" | Format-Table -Property @{E={$_.OS};L="OS";width=30},@{E={$_.Arch};L="Arch";width=10},@{E={$_.KBs};L="KBs";width=500} | Out-String

  #$badSUVP= $badkbList | select-object "OS","Arch","KBs" | Format-Table -Property @{E={$_.OS};L="OS";width=30},@{E={$_.Arch};L="Arch";width=10},@{E={$_.KBs};L="KBs";width=500} | Out-String


  $goodSUVP= $goodkbList | select-object "OS","Arch","KBs" | Format-Table -Property @{Name = 'OS ';Expression = {"{0,6}" -f $PSItem.OS}},@{Name = 'Arch ';Expression = {"{0,5}" -f $PSItem.Arch}},@{Name = 'KBs';Expression = {"{0,6}" -f $PSItem.KBs}} -AutoSize | Out-String

  $badSUVP= $badkbList | select-object "OS","Arch","KBs" | Format-Table -Property @{Name = 'OS ';Expression = {"{0,6}" -f $PSItem.OS}},@{Name = 'Arch ';Expression = {"{0,5}" -f $PSItem.Arch}},@{Name = 'KBs';Expression = {"{0,6}" -f $PSItem.KBs}} -AutoSize | Out-String



   try {
       $x = Add-GSChatButton -Text "Version Check" -OnClick (Add-GSChatOnClick -Url "https://$($bstarServer):9099/BASR/v2.0/BLSProxy/Projects/SUVP/Versions") -Verbose -OutVariable button1 |

  Add-GSChatTextParagraph -Text "Update Files By OS","$($goodSUVP)" |
  Add-GSChatTextParagraph -Text "Skipped Files By OS","$($badSUVP)" |Add-GSChatCardSection -SectionHeader "Version $($version) of SUVP is available in the CDA environment" -OutVariable sect1 |
    Add-GSChatCardSection -SectionHeader "What should we do?" -OutVariable sect2 |
    Add-GSChatCard -HeaderTitle "Update Notification    "  -OutVariable card |
    Add-GSChatTextParagraph -Text "Questions posted to this channel will not be seen. If you have questions about SUVP or CDA please " |
    Add-GSChatCardSection -SectionHeader "This is an auto-generated message posted to an unmonitored channel" -OutVariable sect2 | Add-GSChatButton -Text "Contact us" -OnClick (Add-GSChatOnClick -Url "https://confluence.trellix.com/display/PDS/Contact+Us") -Verbose -OutVariable button3 |
    Send-GSChatMessage -Text "New SUVP drop" -FallbackText "<b>Update Notification</b>" -Webhook "https://chat.googleapis.com/v1/spaces/AAAAlTgTEW4/messages?key=AIzaSyDdI0hCZtE6vySjMm-WEfRq3CPzqKqqsHI&token=9ahxWoBo5ng_JZoWwjHe3EvWG9C2HZi7qA-U4uCW_BY"

       "Update posted to Gchat"
   }
   catch {
       "Error posting to Gchat: $_.Exception.Message"
   }
}

Write-Host "INFO: Clearing variables" 
Remove-Variable cdaOnCdaConfigId, runTestConfigId, bstarServer, cacheServer, version, podNum -ErrorAction SilentlyContinue