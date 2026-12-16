@echo off
if '%1'=='' goto usage


IF /I %1==start goto validcommand
IF /I %1==stop goto validcommand
IF /I %1==revert goto validate
IF /I %1==create goto validate

echo ERROR: %1 is not a valid command
goto done

:validate
if '%2'=='' goto missingparam

goto validcommand

:missingparam
echo ERROR: a required param is missing
goto usage

:validcommand
echo Performing %1 operation on the pod. This may take several minutes...
IF /I %1==start powershell -Command "Invoke-RestMethod -Method Post -TimeoutSec 600 -Uri http://localhost:7071/v1/PodMgmt/PodStart"
IF /I %1==stop   powershell -Command "Invoke-RestMethod -Method Post -TimeoutSec 600 -Uri http://localhost:7071/v1/PodMgmt/PodStop"
IF /I %1==revert powershell -Command "Invoke-RestMethod -Method Post -TimeoutSec 600 -Uri http://localhost:7071/v1/PodMgmt/PodSnapshotRevert?name=%2"
IF /I %1==create powershell -Command "Invoke-RestMethod -Method Post -TimeoutSec 600 -Uri http://localhost:7071/v1/PodMgmt/PodSnapshotCreate?name=%2"

goto done

:usage
echo.
echo USAGE:
echo PodManager.bat ^<Action^> [SnapshotName]
echo    Action (not case sensitive):
echo       START - Starts all the VMs in the pod in the proper order. Waits
echo                for AHs to be ready before starting clients. 
echo       STOP   - Stops all the VMs in the pod in the proper order
echo       REVERT - Reverts all the VMs in the pod to the snapshot specified in SnapshotName
echo       CREATE - Takes a snapshot of all the VMs in the pod with a name specified in SnapshotName
echo    SnapshotName is required for REVERT and CREATE
echo.
echo EXAMPLES:
echo    To turn off all VMs
echo       PodManager.bat stop
echo    To create a snapshot called Baseline
echo       PodManager.bat create Baseline
echo.

:done