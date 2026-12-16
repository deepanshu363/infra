
param(
    [Parameter(Mandatory=$true)][String] $npsZip,
    [Parameter(Mandatory=$true)][String] $targetEnv
)

$MyDir = [System.IO.Path]::GetDirectoryName($myInvocation.MyCommand.Definition)
Import-Module $MyDir\CDAHelpers.ps1

if(!(Test-Path "$npsZip"))
{
    Write-Host "NPS Release does not exist"
    Exit(1)
}

# Prod
if($targetEnv -like "CleanProd")
{
    $allMachines = "cdajmaprod001.beaeng.mfeeng.org", "cdajmaprod002.beaeng.mfeeng.org", "cdajmaprod003.beaeng.mfeeng.org", "cdajmaprod004.beaeng.mfeeng.org", "cdajmaprod005.beaeng.mfeeng.org", "cdarprprod001.beaeng.mfeeng.org"
}
elseif ($targetEnv -like "CleanStage")
{
    $allMachines = "cdajmastage001.beaeng.mfeeng.org", "cdajmastage002.beaeng.mfeeng.org", "cdajmastage003.beaeng.mfeeng.org", "cdajmastage004.beaeng.mfeeng.org", "cdajmastage005.beaeng.mfeeng.org", "cdarprstage001.beaeng.mfeeng.org"
}
elseif ($targetEnv -like "CleanStage2")
{
    $allMachines = "cdajmastage21.beaeng.mfeeng.org", "cdajmastage22.beaeng.mfeeng.org", "cdajmastage23.beaeng.mfeeng.org", "cdajmastage24.beaeng.mfeeng.org", "cdajmastage25.beaeng.mfeeng.org", "cdarprstage2.beaeng.mfeeng.org"
}
elseif ($targetEnv -like "CleanStage3")
{
    $allMachines = "cdajmastage31.beaeng.mfeeng.org", "cdajmastage32.beaeng.mfeeng.org", "cdajmastage33.beaeng.mfeeng.org", "cdajmastage34.beaeng.mfeeng.org", "cdajmastage35.beaeng.mfeeng.org", "cdarprstage3.beaeng.mfeeng.org"
}
elseif ($targetEnv.length -eq 3)
{
    $allMachines = "$($targetEnv)cdajmav2.cda.bea.lab", "$($targetEnv)cdareaperv2.cda.bea.lab"
    Write-Host "targetEnv is CDA-on-CDA: " $allMachines
}
else
{
    Write-Host "targetEnv is not known to us: $targetEnv"
    Exit(1)
}

ForEach ($theMachine in $allMachines)
{
    Write-Host "Operating on machine $theMachine"
    $nraResp = Check-NRARunning $theMachine -writeOutput
    #Write-Host $nraResp
    if (-Not $nraResp)
    {
        Write-Host "Machine is not running or NRA is not available $theMachine" -ForegroundColor Red
        Exit(1)
    }

    if (!(File-Exists $theMachine "C:\\Automation\\7za.exe"))
    {
        Write-Host "Uploading 7za.exe"
        if (!(UploadFile-WithNRA $theMachine "c:\\release\\7za.exe" "C:\\Automation\\7za.exe"))
        {
            Write-Error "Unable to upload 7za.exe zip to machine $theMachine" -ForegroundColor Red
            Exit(1)
        }
    } else {
        Write-Host "Skipping upload of 7za.exe"
    }

    Write-Host "Deleting old ZIPs in c:\Automation directory $theMachine"
    $deleteCommand = "c:\windows\system32\cmd.exe /c del C:\Automation\NodeProv\NodeProv*.zip /S /Q"
    if(!(Execute-WithNRA $theMachine $deleteCommand))
    {
        Write-Host "Unable to delete zip files in C:\Automation directory $theMachine" -ForegroundColor Red
        Exit(1)
    }

    if (!(UploadFile-WithNRA $theMachine "$npsZip" "C:\\Automation\\NodeProv\\NodeProv.zip"))
    {
        Write-Error "Unable to upload NPS zip to machine $theMachine" -ForegroundColor Red
        Exit(1)
    }

    $unzipCmd = "c:\automation\7za.exe x c:\automation\NodeProv\NodeProv.zip -oc:\automation\NodeProv -r -y"
    #Write-Host $unzipCmd
    Write-Host "Unzipping NPS into $theMachine instance"
    if(!(Execute-WithNRA $theMachine $unzipCmd))
    {
        Write-Host "Unable to unzip NPS to machine instance $theMachine" -ForegroundColor Red
        Exit(1)
    }
    #Start-Job -Name $theMachine -ScriptBlock $checkAndUpload -ArgumentList $theMachine
}

Write-Host "Done"

Exit(0)
