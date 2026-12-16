@ECHO OFF
SETLOCAL EnableDelayedExpansion

echo %DATE% %TIME%

REM set guid=%1
REM set jqmFqdn=%2
REM set task=%3

set scriptDir=%~dp0
echo scriptDir = %scriptDir%
cd %scriptDir%\..\..
echo currentWorkingDir = %CD%

set jobRoot=c:\npsjobs\%1\

IF NOT "%4"=="" goto BRADDOESNTLIKETHISSTEP

:REGULARSTEP
ECHO %DATE% %TIME% I'm in REGULARSTEP
echo step = %3
mkdir %jobRoot%
appLayer\7-Zip\7z.exe x "NodeProv.zip" -o%jobRoot% -r -y -bd
cd %jobRoot%
set npsJarFileName=NodeProv-%3.jar
REN "NodeProv.jar" %npsJarFileName%
java.exe -cp libs\bcprov-jdk15on-1.65.jar;%npsJarFileName% com.mcafee.mis.aasdk.ProvJob --task executeStep --guid %1 --jqmFqdn %2 --step %3 --outputFile workOutput.json
set AASDK_EXITCODE=%ERRORLEVEL%
goto CLEANUP_WORKER

:BRADDOESNTLIKETHISSTEP
ECHO %DATE% %TIME% I'm in BRADDOESNTLIKETHISSTEP
REM echo step = %3 jobQueueStepId = %4
REM set npsJarFileName=NodeProv.jar
REM java.exe -cp libs\bcprov-jdk15on-1.65.jar;%npsJarFileName% com.mcafee.mis.aasdk.ProvJob --task executeStep --guid %1 --jqmFqdn %2 --step %3 --jobQueueStepId %4 --outputFile workOutput.json
REM set AASDK_EXITCODE=%ERRORLEVEL%
REM goto CLEANUP_WORKER

:CLEANUP_WORKER
ECHO %DATE% %TIME% I'm in CLEANUP_WORKER
REM -- ONLY IF this is a worker, cleanup the jobRoot\jobGuid folder to save disk space
REM -- TODO: Find a better way to know if this is a worker
cd %jobRoot%
IF x%CD:C:\npsjobs\=%==x%CD% goto ALL_DONE
REM -- AUTOMATIOO-6583 - Remove aasdk jar
del /s /q %npsJarFileName% AASDKService.exe
REM -- AUTOMATIOO-6583 - Remove all directories under %CD% except "logs" folder
REM -- for /f "tokens=*" %%i in ('dir /a:d /b') DO if not "%%i"=="logs" rmdir /s /q %%i -- This approach delete the batchscript and returning ERRORLEVEL 1 to caller
REM NPS: TODO: Uncomment the line below when we reach Prod
rmdir /s /q appLayer Artifacts configs libs
ECHO %DATE% %TIME% I'm in CLEANUP_WORKER and finished cleaning up files/dirs
goto ALL_DONE

:ALL_DONE
@ECHO ON
exit %AASDK_EXITCODE%