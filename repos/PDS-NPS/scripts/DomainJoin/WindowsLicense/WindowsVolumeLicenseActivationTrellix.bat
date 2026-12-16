@ECHO off
setlocal enabledelayedexpansion

:: Jump straight to windowsCheck, bypassing the network check entirely
GOTO windowsCheck

:serverCheckEntSec
  CLS
  ECHO Checking network connection to VL server, please wait...
  Ping -n 1 us2appkms1.corp.entsec.com >NUL
  IF %ERRORLEVEL% EQU 0 GOTO windowsCheck
  ECHO Could not connect to VL server. Please check your connection and make sure server is up.
  timeout /t -1
  GOTO EXIT

::-------------------------------------------------------------------------------

:windowsCheck
  CLS
  FOR /F "skip=2 tokens=2,*" %%A IN ('reg.exe query "HKLM\SOFTWARE\Microsoft\Windows NT\CurrentVersion" /v "ProductName"') DO SET "OSversion=%%B"
  ECHO Detected OS version: %OSversion%.
  if "%3"=="" (
      ECHO No parameters have been provided. Use license key based on os version found above.
      SET "OSVer=none"
      IF /i "%OSversion%" EQU "Windows 7 Enterprise" SET "OSVer=windows1"
      IF /i "%OSversion%" EQU "Windows 7 Professional" SET "OSVer=windows2"
      IF /i "%OSversion%" EQU "Windows 8 Enterprise" SET "OSVer=windows3"
      IF /i "%OSversion%" EQU "Windows 8 Professional" SET "OSVer=windows4"
      IF /i "%OSversion%" EQU "Windows 8.1 Enterprise" SET "OSVer=windows5"
      IF /i "%OSversion%" EQU "Windows 8.1 Professional" SET "OSVer=windows6"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise" SET "OSVer=windows7"
      IF /i "%OSversion%" EQU "Windows 11 Enterprise" SET "OSVer=windows7"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise multi-session" SET "OSVer=windows7"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise for Virtual Desktops" SET "OSVer=windows7"
      IF /i "%OSversion%" EQU "Windows 10 Pro" SET "OSVer=windows8"
      IF /i "%OSversion%" EQU "Windows 11 Pro" SET "OSVer=windows8"
      IF /i "%OSversion%" EQU "Windows Server (R) 2008 Enterprise" SET "OSVer=windows9"
      IF /i "%OSversion%" EQU "Windows Server (R) 2008 Standard" SET "OSVer=windows10"
      IF /i "%OSversion%" EQU "Windows Server (R) 2008 Datacenter" SET "OSVer=windows11"
      IF /i "%OSversion%" EQU "Windows Server 2008 R2 Enterprise" SET "OSVer=windows12"
      IF /i "%OSversion%" EQU "Windows Server 2008 R2 Standard" SET "OSVer=windows13"
      IF /i "%OSversion%" EQU "Windows Server 2008 R2 Datacenter" SET "OSVer=windows14"
      IF /i "%OSversion%" EQU "Windows Server 2012 Server Standard" SET "OSVer=windows15"
      IF /i "%OSversion%" EQU "Windows Server 2012 Datacenter" SET "OSVer=windows16"
      IF /i "%OSversion%" EQU "Windows Server 2012 R2 Standard" SET "OSVer=windows17"
      IF /i "%OSversion%" EQU "Windows Server 2012 R2 Datacenter" SET "OSVer=windows18"
      IF /i "%OSversion%" EQU "Windows Server 2012 R2 Essentials" SET "OSVer=windows19"
      IF /i "%OSversion%" EQU "Windows Server 2016 Standard" SET "OSVer=windows20"
      IF /i "%OSversion%" EQU "Windows Server 2016 Datacenter" SET "OSVer=windows21"
      IF /i "%OSversion%" EQU "Windows Server 2016 Essentials" SET "OSVer=windows22"
      IF /i "%OSversion%" EQU "Windows Server 2019 Standard" SET "OSVer=windows23"
      IF /i "%OSversion%" EQU "Windows Server 2019 Datacenter" SET "OSVer=windows24"
      IF /i "%OSversion%" EQU "Windows Server 2019 Essentials" SET "OSVer=windows25"
      IF /i "%OSversion%" EQU "Windows Server 2022 Standard" SET "OSVer=windows26"
      IF /i "%OSversion%" EQU "Windows Server 2022 Datacenter" SET "OSVer=windows27"
      IF /i "%OSversion%" EQU "Windows Server Standard" SET "OSVer=windows28"
      IF /i "%OSversion%" EQU "Windows Server Datacenter" SET "OSVer=windows29"
      IF /i "%OSversion%" EQU "Windows 10 Education" SET "OSVer=windows30"
      IF /i "%OSversion%" EQU "Windows 11 Education" SET "OSVer=windows30"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise LTSC 2019" SET "OSVer=windows31"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise LTSC 2021" SET "OSVer=windows31"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise N LTSC 2019" SET "OSVer=windows32"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise N LTSC 2021" SET "OSVer=windows32"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise LTSB 2016" SET "OSVer=windows33"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise N LTSB 2016" SET "OSVer=windows34"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise 2015 LTSB" SET "OSVer=windows35"
      IF /i "%OSversion%" EQU "Windows 10 Enterprise 2015 LTSB N" SET "OSVer=windows36"
      IF /i "%OSversion%" EQU "Windows Server 2025 Standard" SET "OSVer=windows37"
      IF /i "%OSversion%" EQU "Windows Server 2025 Datacenter" SET "OSVer=windows38"
  ) else (
      ECHO License key sent over: %3. Use that for activation instead.
      SET "OSVer=windowsUseLicenseKey"
  )
  GOTO windowsActivationCorpzone

:windowsActivationCorpzone
  IF /i "%OSVer%" EQU "none" GOTO unknownOS
  ECHO Trying to activate %OSversion%...
  ECHO Please wait.
  ECHO.
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /skms us2appkms1.corp.entsec.com:1688
  GOTO %OSVer%
  
:windows1 ::Windows 7 Enterprise
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk 33PXH-7Y6KF-2VJC9-XBBR8-HVTHH >NUL
  GOTO activateOS

:windows2 ::Windows 7 Professional
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk FJ82H-XT6CR-J8D7P-XQJJ2-GPDD4 >NUL
  GOTO activateOS

:windows3 ::Windows 8 Enterprise
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk 32JNW-9KQ84-P47T8-D8GGY-CWCK7 >NUL
  GOTO activateOS

:windows4 ::Windows 8 Professional
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk NG4HW-VH26C-733KW-K6F98-J8CK4 >NUL
  GOTO activateOS

:windows5 ::Windows 8.1 Enterprise
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk MHF9N-XY6XB-WVXMC-BTDCT-MKKG7 >NUL
  GOTO activateOS

:windows6 ::Windows 8.1 Professional
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk GCRJD-8NW9H-F2CDX-CCM8D-9D6T9 >NUL
  GOTO activateOS

:windows7 ::Windows 10/11 Enterprise (multi-session, for Virtual Desktops)
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk NPPR9-FWDCX-D2C8J-H872K-2YT43 >NUL
  GOTO activateOS

:windows8 ::Windows 10/11 Professional
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk W269N-WFGWX-YVC9B-4J6C9-T83GX >NUL
  GOTO activateOS

:windows9 ::Windows Server (R) 2008 Enterprise
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk YQGMW-MPWTJ-34KDK-48M3W-X4Q6V >NUL
  GOTO activateOS

:windows10  ::Windows Server (R) 2008 Standard
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk TM24T-X9RMF-VWXK6-X8JC9-BFGM2 >NUL
  GOTO activateOS

:windows11 ::Windows Server (R) 2008 Datacenter
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk 7M67G-PC374-GR742-YH8V4-TCBY3 >NUL
  GOTO activateOS

:windows12 ::Windows Server 2008 R2 Enterprise
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk 489J6-VHDMP-X63PK-3K798-CPX3Y >NUL
  GOTO activateOS

:windows13 ::Windows Server 2008 R2 Standard
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk YC6KT-GKW9T-YTKYR-T4X34-R7VHC >NUL
  GOTO activateOS

:windows14 ::Windows Server 2008 R2 Datacenter
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk 74YFP-3QFB3-KQT8W-PMXWJ-7M648 >NUL
  GOTO activateOS

:windows15 ::Windows Server 2012 Server Standard
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk XC9B7-NBPP2-83J2H-RHMBY-92BT4 >NUL
  GOTO activateOS

:windows16 ::Windows Server 2012 Datacenter
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk 48HP8-DN98B-MYWDG-T2DCC-8W83P >NUL
  GOTO activateOS

:windows17 ::Windows Server 2012 R2 Standard
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk D2N9P-3P6X9-2R39C-7RTCD-MDVJX >NUL
  GOTO activateOS

:windows18 ::Windows Server 2012 R2 Datacenter
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk W3GGN-FT8W3-Y4M27-J84CP-Q3VJ9 >NUL
  GOTO activateOS

:windows19 ::Windows Server 2012 R2 Essentials
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk KNC87-3J2TX-XB4WP-VCPJV-M4FWM >NUL
  GOTO activateOS

:windows20 ::Windows Server 2016 Standard
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk WC2BQ-8NRM3-FDDYY-2BFGV-KHKQY >NUL
  GOTO activateOS

:windows21 ::Windows Server 2016 Datacenter
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk CB7KF-BWN84-R7R2Y-793K2-8XDDG >NUL
  GOTO activateOS

:windows22 ::Windows Server 2016 Essentials
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk JCKRF-N37P4-C2D82-9YXRT-4M63B >NUL
  GOTO activateOS

:windows23 ::Windows Server 2019 Standard
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk N69G4-B89J2-4G8F4-WWYCC-J464C >NUL
  GOTO activateOS

:windows24 ::Windows Server 2019 Datacenter
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk WMDGN-G9PQG-XVVXX-R3X43-63DFG >NUL
  GOTO activateOS

:windows25 ::Windows Server 2019 Essentials
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk WVDHN-86M7X-466P6-VHXV7-YY726 >NUL
  GOTO activateOS

:windows26 ::Windows Server 2022 Standard
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk VDYBN-27WPP-V4HQT-9VMD4-VMK7H >NUL
  GOTO activateOS

:windows27 ::Windows Server 2022 Datacenter
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk WX4NM-KYWYW-QJJR4-XV3QB-6VM33 >NUL
  GOTO activateOS

:windows28 ::Windows Server Standard
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk N2KJX-J94YW-TQVFB-DG9YT-724CC >NUL
  GOTO activateOS

:windows29 ::Windows Server Datacenter
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk 6NMRW-2C8FM-D24W7-TQWMY-CWH2D >NUL
  GOTO activateOS

:windows30 ::Windows 10/11 Education
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk NW6C2-QMPVW-D7KKK-3GKT6-VCFB2 >NUL
  GOTO activateOS

:windows31 ::Windows 10 Enterprise LTSC 2019/2021
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk M7XTQ-FN8P6-TTKYV-9D4CC-J462D >NUL
  GOTO activateOS

:windows32 ::Windows 10 Enterprise N LTSC 2019/2021
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk 92NFX-8DJQP-P6BBQ-THF9C-7CG2H >NUL
  GOTO activateOS

:windows33 ::Windows 10 Enterprise LTSB 2016
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk DCPHK-NFMTC-H88MJ-PFHPY-QJ4BJ >NUL
  GOTO activateOS

:windows34 ::Windows 10 Enterprise N LTSB 2016
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk QFFDN-GRT3P-VKWWX-X7T3R-8B639 >NUL
  GOTO activateOS

:windows35 ::Windows 10 Enterprise 2015 LTSB
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk WNMTR-4C88C-JK8YV-HQ7T2-76DF9 >NUL
  GOTO activateOS

:windows36 ::Windows 10 Enterprise 2015 LTSB N
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk 2F77B-TNFGY-69QQF-B8YKP-D69TJ >NUL
  GOTO activateOS

:windows37 ::Windows Server 2025 Standard
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk NC2GR-439FX-72988-R362W-GVPQ3 >NUL
  GOTO activateOS
  
:windows38 ::Windows Server 2025 Datacenter
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk 4K2NW-99WKC-96292-GPKHY-F9GDG >NUL
  GOTO activateOS

:windowsUseLicenseKey :: Use license key (not null) passed in through machine attributes
   if /i "%4"=="true" {
    ECHO "This machine is to be a Datacenter version"
    Dism /online /Set-Edition:ServerDatacenter /AcceptEula /ProductKey:%3 /NoRestart
  }
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ipk %3 >NUL
  GOTO activateOS


:activateOS
  cscript.exe "%Systemroot%\system32\slmgr.vbs" /ato
  timeout /t 5
  GOTO EXIT

:unknownOS :: OS version not found
  ECHO Unable to determine the version of the os...
  timeout /t 5
  GOTO EXIT
  
:noKey
  ECHO The VL key does not yet work for %OSversion%...
  timeout /t 5
  GOTO EXIT

::-------------------------------------------------------------------------------

:EXIT
  exit
