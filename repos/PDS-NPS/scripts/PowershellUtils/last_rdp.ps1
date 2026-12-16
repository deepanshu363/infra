Get-WinEvent -MaxEvents 1 -FilterHashtable @{LogName='Microsoft-Windows-TerminalServices-RemoteConnectionManager/Operational';ID=1149} | ForEach {  
	(Get-Date ($_.TimeCreated) -Format 'yyyy-MM-dd hh:mm:ss')  + ',' + $_.Message.split([char]13)[2..4].trim().split(":")[1]  
}