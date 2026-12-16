#################################################################################################################################
# This script will update C:\Program Files (x86)\McAfee\ePolicy Orchestrator\Server\conf\orion\log-config.xml
# in the ePO Machine with the log level specified in the arg
# Refer https://kc.mcafee.com/corporate/index?page=content&id=KB52369
# Usage : powershell -ExecutionPolicy Unrestricted -File SetEPOLogLevel.ps1 <logLevel>
#################################################################################################################################

Param(
  [string]$logLevel
)
$file = "C:\Program Files (x86)\McAfee\ePolicy Orchestrator\Server\conf\orion\log-config.xml"
$line = Select-String -Path $file -Pattern "priority value"
$currentLogLevel = ($line -split '"')[1]
(Get-Content $file) -replace "<priority value =`"$($currentLogLevel)`" />", "<priority value =`"$($logLevel)`" />" | Set-Content $file