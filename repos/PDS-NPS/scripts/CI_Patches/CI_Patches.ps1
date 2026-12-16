############################## Setting Up params ##############################

Param(
  [Parameter( 
    Mandatory=$true,
    HelpMessage="Path to folder containing the MSU files and the Excel manifest file")]
  [string] $downloadRoot,
  [Parameter( 
    Mandatory=$true,
    HelpMessage="Version of this CI update. Format: 0.0.YYYY.MMDDHH.BUILD_NUM. If omitted then current date/time is used to build the version number.")]
  [string] $version,
  [Parameter( 
    Mandatory=$false,
    HelpMessage="Install the SFTP module for copying files to cache.")]
  [switch] $InstallSFTP,
  [Parameter( 
    Mandatory=$true,
    HelpMessage="If omitted a test run will not occur.")]
  [string] $SFTPPass,
  [Parameter( 
    Mandatory=$true,
    HelpMessage="Uploading the msu files on to production cache server")]
  [string] $cacheServer,
  [Parameter( 
    Mandatory=$true,
    HelpMessage="Mention the OS for following the folder structure")]
  [string] $OS
  )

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

# Make sure the SFTP module is installed if file copies are needed

    if( (Get-Module -ListAvailable Posh-SSH).length -eq 0) {
        Write-Host -ForegroundColor Red "You do not have POSH-SSH installed."
        "To install it run this script with the InstallSFTP command line switch"
        "   CI_Patch.ps1 -InstallSFTP"
        exit
    }

############################## Script Starts from here ##############################
  
#Create local Folder structure 
New-Item -Path "$($downloadRoot)\$($OS)\$($version)\" -ItemType Directory

$Finalfolder = "$downloadRoot\" + "$($OS)\" + $version
$remotePath = "/Artifacts/CI_Patches/$($OS)/" + ($version -replace '\.', '/')

#Copy the msu files
Copy-Item -Path "$($downloadroot)\*.msu" -Destination "$Finalfolder" -Recurse

#Create a manifest file
Get-ChildItem -Path $downloadRoot\*.msu -Name | Out-File -FilePath "$($Finalfolder)\$($version).txt"

# Try uploading manifest file to Artifactory using - svc-art_cda-bstar@corp.entsec.com
try 
    {
        cd "$($downloadRoot)\$($OS)" 
        jf rt u "$($version)\*.txt" InteropFileMaster-local/CI_Patches/$($OS)/ --insecure-tls
    }
catch {
    Write-Host -ForegroundColor Red "Not able to upload, Check access / setup for Artifactory"
    "To process CI_Patches Artifactory access should be setup on this machine."
    exit
}

$pass = ConvertTo-SecureString $SFTPPass -AsPlainText -Force
$credentials =  New-Object System.Management.Automation.PSCredential ("jmsadmin@cda", $pass)

$cred = New-Object System.Management.Automation.PSCredential ("root", $pass)
$sftpSession = New-SFTPSession -ComputerName $cacheServer -Credential $cred -AcceptKey -Port 22
$sftpSessionId = $sftpSession.SessionId
    
New-SFTPItem -SessionId $sftpSessionId -Path $remotePath -ItemType Directory -Recurse

$FinalFiles = Get-ChildItem -path $($Finalfolder) -Name

cd "$($Finalfolder)"

foreach ($file in $FinalFiles) {

Set-SFTPFile -SessionId $sftpSessionId -LocalFile $file -RemotePath $remotePath
Write-Host "File $($File)" -NoNewline; Write-Host "$($templocal) " -ForegroundColor Green -NoNewline;Write-Host "transferred to " -NoNewline;Write-Host "$($remotePath)" -ForegroundColor Green
    }

#Disconnect all SFTP Sessions
Get-SFTPSession | % { Remove-SFTPSession -SessionId ($_.SessionId) }