#!/bin/bash
date

guid=$1
jqmFqdn=$2
taskName=$3

jobRoot=/npsjobs/$guid/

cd /opt/PDS/NodeProv/ || exit 1

AASDK_EXITCODE=99

if [[ "$#" -eq 4 ]]; then
    echo "prov.sh-REGULARSTEP"
    if [[ -f "./NodeProv.jar" ]]; then
      echo "Unzipping NodeProv.zip"
      unzip -o ./NodeProv.zip -d ./
    fi
    pwd
    echo "step = $taskName jobQueueStepId = $4"
    date

    java -cp libs/bcprov-jdk15on-1.65.jar:NodeProv.jar com.mcafee.mis.aasdk.ProvJob --task executeStep --guid "$guid" --jqmFqdn "$jqmFqdn" --step "$taskName" --jobQueueStepId "$4" --outputFile workOutput.json
    AASDK_EXITCODE=$?
else
    echo "prov.sh-FIRST"
    pwd
    echo "step = $taskName"
    mkdir -p "$jobRoot"
    #appLayer\7-Zip\7z.exe x "NodeProv.zip" -o%jobRoot% -r -y -bd
    unzip -o NodeProv.zip -d "$jobRoot"
    cd "$jobRoot" || exit 2
    date

    java -cp libs/bcprov-jdk15on-1.65.jar:NodeProv.jar com.mcafee.mis.aasdk.ProvJob --task executeStep --guid "$guid" --jqmFqdn "$jqmFqdn" --step "$taskName" --outputFile workOutput.json
    AASDK_EXITCODE=$?

    if [[ "$AASDK_EXITCODE" -eq 0 ]]; then
        rm -rf ./NodeProv.jar
        rm -rf ./libs
        rm -rf ./appLayer
    fi
fi


#:CLEANUP_WORKER
#REM -- ONLY IF this is a worker, cleanup the jobRoot\jobGuid folder to save disk space
#REM -- TODO: Find a better way to know if this is a worker
#cd %jobRoot%
#IF x%CD:C:\npsjobs\=%==x%CD% goto ALL_DONE
#REM -- AUTOMATIOO-6583 - Remove aasdk jar
#del /s /q NodeProv.jar AASDKService.exe
#REM -- AUTOMATIOO-6583 - Remove all directories under %CD% except "logs" folder
#REM -- for /f "tokens=*" %%i in ('dir /a:d /b') DO if not "%%i"=="logs" rmdir /s /q %%i -- This approach delete the batchscript and returning ERRORLEVEL 1 to caller
#REM NPS: TODO: Uncomment the line below when we reach Prod
#rmdir /s /q appLayer Artifacts configs libs
#goto ALL_DONE

#:ALL_DONE
#@ECHO ON
exit $AASDK_EXITCODE
