$backupDir = "H:\CDA\PROD-DB"
$numBackToKeep = 30
$numBack = (Get-ChildItem -Path $backupDir -recurse -filter *.bak ).Count

Write-Host "Found $numBack backups in $backupDir"

Get-ChildItem -Path $backupDir -recurse -filter *.bak | Where-Object { $_.CreationTime.Date -lt (Get-Date).Date + 1 } | Sort-Object CreationTime -Descending | Select-Object -Last ($numBack - $numBackToKeep) | remove-item -verbose -recurse
