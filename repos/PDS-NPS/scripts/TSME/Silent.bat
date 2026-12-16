@echo off
REM ########Copyright (C) 2011-2012 McAfee, Inc.  All rights reserved. ##########


REM *****************************************************************************************************
REM Customization fields: You can modify any of these parameters for customized silent installation.
REM *****************************************************************************************************

REM Example: SET ADMIN_EMAIL_ID=administrator@msme.com
SET ADMIN_EMAIL_ID=

REM Example: SET AUTO_UPDATE=1
SET AUTO_UPDATE=

REM Example: SET INSTALL_DIR=%Programfiles(x86)%\McAfee\MSME
SET INSTALL_DIR=

REM Example: SET NEED_DESKTOP_SHORTCUT=1 [Yes = 1, No = 0]
SET NEED_DESKTOP_SHORTCUT=1

REM Example: SET DB_PATH_CHANGED=1  DATABASEDIR=<New Postgres DB Location>
REM SET DB_PATH_CHANGED=1
REM SET DATABASEDIR=C:\TestDB

SET DB_PATH_CHANGED=
SET DATABASEDIR=

REM EXAMPLE: SET QUARANTINE_MECHANISM=1 for local; QUARANTINE_MECHANISM=2 for MQM
SET QUARANTINE_MECHANISM=
REM EXAMPLE: SET MQMIPADDRESS=127.0.0.1
SET MQMIPADDRESS=
REM EXAMPLE: SET MQMPORTNUMBER=80 for http; 443 for HTTPs; 49500 for RPC.
SET MQMPORTNUMBER=
REM EXAMPLE: SET MQM_COMMUNICATION_MECHANISM=0 for RPC; 1 for HTTP; 2 for HTTPs
SET MQM_COMMUNICATION_MECHANISM=

REM EXAMPLE:Silent License Agreement AGREE_TO_LICENSE=Yes
SET AGREE_TO_LICENSE=Yes

REM *********************************************************************
REM ################ Please do not modify anything below ################
REM *********************************************************************

IF [%INSTALL_DIR%] == [] GOTO SETDABASEDIR
SET INSTALL_DIR=%INSTALL_DIR:"=%
:SETDABASEDIR
IF [%DB_PATH_CHANGED%] == [] GOTO SETCOMMANDPARAM
SET DATABASEDIR=%DATABASEDIR:"=%
:SETCOMMANDPARAM

REM SET commandParam="/qn /log \"%SystemDrive%\MSMEInstallLogs.log\"
REM SET commandParam="/qn ICD.AGREE_TO_LICENSE=Yes

SET commandParam="/qn

IF [%AGREE_TO_LICENSE%] == [] GOTO ADMINEMAIL_FLAG
set commandParam=%commandParam% ICD.AGREE_TO_LICENSE=%AGREE_TO_LICENSE%


:ADMINEMAIL_FLAG
IF [%ADMIN_EMAIL_ID%] == [] GOTO AUTO_UPDATE_FLAG
set commandParam=%commandParam% PP_ADMINEMAIL=%ADMIN_EMAIL_ID%
:AUTO_UPDATE_FLAG
IF [%AUTO_UPDATE%] == [] GOTO NEED_DESKTOP_SHORTCUT
set commandParam=%commandParam% RUNAUTOUPDATE=%AUTO_UPDATE%
:NEED_DESKTOP_SHORTCUT
IF [%NEED_DESKTOP_SHORTCUT%] == [] GOTO INSTALL_DIR_FLAG
set commandParam=%commandParam% NEED_DESKTOP_SHORTCUT=%NEED_DESKTOP_SHORTCUT%
:INSTALL_DIR_FLAG
IF ["%INSTALL_DIR%"] == [] GOTO QUARANTINE_MECHANISM
set commandParam=%commandParam% INSTALLDIR=\"%INSTALL_DIR%\"

:QUARANTINE_MECHANISM
IF [%QUARANTINE_MECHANISM%] == [] GOTO MQM_COMMUNICATION_MECHANISM
set commandParam=%commandParam% ICD.QUARANTINE_MECHANISM=%QUARANTINE_MECHANISM%
IF [%QUARANTINE_MECHANISM%] == [2] (
	set commandParam=%commandParam% USES_MQM=1
)
:MQM_COMMUNICATION_MECHANISM
IF [%MQM_COMMUNICATION_MECHANISM%] == [] GOTO MQMIPADDRESS
set commandParam=%commandParam% ICD.MQM_QUARANTINE_MECHANISM=%MQM_COMMUNICATION_MECHANISM%
:MQMIPADDRESS
IF [%MQMIPADDRESS%] == [] GOTO MQMPORTNUMBER
set commandParam=%commandParam% ICD.MQMIPADDRESS=\"%MQMIPADDRESS%\"
:MQMPORTNUMBER
IF [%MQMPORTNUMBER%] == [] GOTO DB_PATH_CHANGED
set commandParam=%commandParam% ICD.MQMPORTNUMBER=%MQMPORTNUMBER%

:DB_PATH_CHANGED
IF [%DB_PATH_CHANGED%] == [] GOTO END_PARAM_FLAG
IF ["%DATABASEDIR%"] == [] GOTO END_PARAM_FLAG
set commandParam=%commandParam% DB_PATH_CHANGED=%DB_PATH_CHANGED%
set commandParam=%commandParam% DATABASEDIR=\"%DATABASEDIR%\"




:END_PARAM_FLAG
REM set commandParam=%commandParam%"
FOR /F "tokens=3 delims= " %%A IN ('REG QUERY "HKEY_LOCAL_MACHINE\SYSTEM\CurrentControlSet\Control\Session Manager\Environment" /v PROCESSOR_ARCHITECTURE') DO SET arch=%%A
IF /I "%arch%" == "amd64" goto SETUP_X64

:SETUP_X64
REM It is a 64 bit system, Install the Setup_x64.exe
set commandParam=%commandParam%"
cd /d "%~dp0"
setup_x64_eval.exe /S /v%commandParam%

:END
EXIT /B
