@echo off
setlocal enableDelayedExpansion

REM These are default values
set "true=1==1"
set "false=1==0"
set "target=%1"
set "map=%false%"
set newline=^& echo.
set "found_unc="
set "found_local="

REM Modify these as needed for your local usage
set "return_unc=%true%"
set "return_local=%false%"
set "open_paths=%true%"

IF NOT EXIST K: set map=true
IF NOT EXIST L: set map=true
IF NOT EXIST M: set map=true

REM the expansion breaks passwords with certain special characters
setlocal DisableDelayedExpansion
if %map%==true set /p "pass=Enter the jmsadmin password for mapping shares:"

IF NOT EXIST K: NET USE K: \\cdajmastage001.beaeng.mfeeng.org\c$ /u:CDA\jmsadmin %pass%
IF NOT EXIST L: NET USE L: \\cdajmastage002.beaeng.mfeeng.org\c$ /u:CDA\jmsadmin %pass%
IF NOT EXIST M: NET USE M: \\cdajmastage003.beaeng.mfeeng.org\c$ /u:CDA\jmsadmin %pass%
setlocal enableDelayedExpansion
