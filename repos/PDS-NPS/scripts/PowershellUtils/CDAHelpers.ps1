Function Check-NRARunning {
    param(
        [string] $fqdn,
        [switch] $writeOutput
    )

    Write-Host "Checking if NRA is running on $fqdn"

    $url = "http://" + $fqdn + ":9092/v1.0/version"

    try {
        $response = Invoke-WebRequest -Uri $url -TimeoutSec 10
        if($writeOutput)
        {
            Write-Host $response
        }
        return $true
    } catch {
        Write-Host "An error occurred during Check-NRARunning:" -ForegroundColor Red
        Write-Host $_ -ForegroundColor Red
        return $false
    }
}

Function UploadFile-WithNRA {
    param(
        [string] $fqdn,
        [string] $srcFile,
        [string] $destFile
    )

    Write-Host "Uploading $srcFile to $fqdn / $destFile"

    $uri = "http://" + $fqdn + ":9092/v1.0/copyfile"

    $headers = New-Object "System.Collections.Generic.Dictionary[[String],[String]]"
    $headers.Add("filename", $destFile)
    $fileBin = [System.IO.File]::ReadAllBytes($srcFile)

    try {
        #$response = Invoke-WebRequest -Uri $url -TimeoutSec 10
        #$response = Invoke-RestMethod -Uri $uri -Method Post -InFile $srcFile -Headers $headers -ContentType 'application/octet-stream'
        $response = Invoke-RestMethod -Uri $uri -Method Post -Body $fileBin -Headers $headers -ContentType 'application/octet-stream'
        return $true
    } catch {
        Write-Host "An error occurred during UploadFile-WithNRA:" -ForegroundColor Red
        Write-Host $_ -ForegroundColor Red
        return $false
    }
}

Function Execute-WithNRA {
    param(
        [string] $fqdn,
        [string] $cmd,
        [switch] $writeOutput
    )

    $uri = "http://" + $fqdn + ":9092/v1.0/execute"

    try {
        #$response = Invoke-WebRequest -Uri $url -TimeoutSec 10
        $response = Invoke-RestMethod -Uri $uri -Method Post -Body $cmd -ContentType 'text/plain'
        if($writeOutput)
        {
            Write-Host "Execute-WithNRA: " + $response
        }
        return $response
    } catch {
        return $false
    }
}

Function File-Exists {
    param(
        [string] $fqdn,
        [string] $filePath,
        [switch] $writeOutput
    )

    $headers = New-Object "System.Collections.Generic.Dictionary[[String],[String]]"
    $headers.Add("path", $filePath)

    $uri = "http://" + $fqdn + ":9092/v1.0/exists/file"

    try {
        #$response = Invoke-WebRequest -Uri $url -TimeoutSec 10
        $response = Invoke-RestMethod -Uri $uri -Method Post -Body $cmd -Headers $headers -ContentType 'text/plain'
        if($writeOutput)
        {
            Write-Host "Execute-WithNRA: " + $response
			Write-Host "Execute-WithNRA: " + $response.result
        }
        return $response.result
    } catch {
        return $false
    }
}