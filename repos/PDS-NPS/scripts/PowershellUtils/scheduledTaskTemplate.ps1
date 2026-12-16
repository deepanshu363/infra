$logfile = "INPUT_OUTPUT_FILE_$(Get-Date -Format 'MM-dd-yyyy_HH-mm-ss').txt"
try{
    Invoke-RestMethod -Uri 'INPUT_URI' -Method INPUT_METHOD -Body 'INPUT_BODY' -ContentType 'INPUT_CONTENTTYPE' >> $logfile
}catch{
    Write-Output "An error occurred:" >> $logfile
    Write-Output $_ >> $logfile
}