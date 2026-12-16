<#
	Script to restore a CDA database into staging or dev. This script has been tested with the following databases:
	- BLS
	- CDA
	
	Before calling this script ensure that the services such as BLS.exe and JobQueueManager.exe and ResourceManager.exe have been stopped, and then restarted again after the script completes.
#>

Param 
(
    [string]$ConfigProps = $(throw "-ConfigProps <filename> is required.")    
)

try
{
    $timestamp = Get-Date -Format o | foreach {$_ -replace ":", "."}
    Echo "Starting at: $timestamp"
    Echo ""
	
	if (!(Test-Path $ConfigProps)) 
    {
		throw [System.IO.FileNotFoundException] "$ConfigProps file could not be found."
	}

    $scriptConfig = ConvertFrom-StringData (Get-Content ./$ConfigProps | Out-String)

	# see the config props file for explanations of these
    $remoteFileShareToRestoreFrom   = $scriptConfig.remoteFileShareToRestoreFrom    
	$remoteFileShareToCopyTo   		= $scriptConfig.remoteFileShareToCopyTo    
    $targetDir                		= $scriptConfig.targetDir    
    $backupSourceFileType     		= $scriptConfig.backupSourceFileType
    $domain                   		= $scriptConfig.domain
    $username                 		= $scriptConfig.username
    $password                 		= $scriptConfig.password
    $toEmailAddress           		= $scriptConfig.toEmailAddress
    $fromEmailAddress         		= $scriptConfig.fromEmailAddress
    $smtpServer               		= $scriptConfig.smtpServer
    $databaseServer           		= $scriptConfig.databaseServer
    $databaseSysAdmin         		= $scriptConfig.databaseSysAdmin
    $databaseSysAdminPassword 		= $scriptConfig.databaseSysAdminPassword
    $databaseName             		= $scriptConfig.databaseName
    $dataFileDir              		= $scriptConfig.dataFileDir
	$logFileDir				  		= $scriptConfig.logFileDir
	$dbCleanupOrResetSQL	  		= $scriptConfig.dbCleanupOrResetSQL
	$dbCleanupOrResetSQLFile  		= $scriptConfig.dbCleanupOrResetSQLFile
	$dbVerifySQL			  		= $scriptConfig.dbVerifySQL
	$sqlVersion				  		= $scriptConfig.sqlVersion	
	$restoreDBCommand		  		= $scriptConfig.restoreDBCommand
	$latestBackupToken		  		= $scriptConfig.latestBackupToken
	$dataFileDirToken		  		= $scriptConfig.dataFileDirToken
	$logFileDirToken		  		= $scriptConfig.logFileDirToken
	$backupDBCommand				= $scriptConfig.backupDBCommand
	$dbNameToken					= $scriptConfig.dbNameToken
	$backupFileNameToken			= $scriptConfig.backupFileNameToken
	$backupFileName					= $scriptConfig.backupFileName
	
	if ( $sqlVersion -eq "SQL2008R2")
	{
		# This is to allow for invoke-sqlcmd to be used with SQL 2008 R2. The machine needs to have the client management objects installed using the SQL Server installer. If not, this error may occur: "The term 'invoke-sqlcmd' is not recognized as the name of a cmdlet, function, script file, or operable program"
		Add-PSSnapin SqlServerCmdletSnapin100
		Add-PSSnapin SqlServerProviderSnapin100
	}
	else
	{
		# SQL 2012 and higher
		Import-Module SqlPs
	}
        
    <# 
        1) connect to file share 
        2) ensure $targetDir exists
        3) copy lastest db bak and replace any existing file with same name
        4) invoke-sql to restore db
    #>

    # establish a connection with the credentials
    Echo "Connecting to remote file share $remoteFileShareToRestoreFrom, please wait..."

	# this may print warnings if the network share is already mapped but under a different user
    & net use $remoteFileShareToRestoreFrom /user:$domain\$username "$password"

    # get the latest backup file by timestamp
    $latestBackup = Get-ChildItem -Path "$remoteFileShareToRestoreFrom\\$backupSourceFileType" | Sort-Object LastWriteTime -Descending | Select-Object -First 1

    Echo "Latest $databaseName backup file is: $latestBackup"
    Echo ""

    if (!(Test-Path $targetDir)) 
    { 
        New-Item -Path $targetDir -ItemType Directory  | Out-Null
    }

    Copy-item $latestBackup $targetDir -Force    

	# replace the tokens in the restore command with the latest backup filename and the target restore dirs
    $restoreDBCommand = $restoreDBCommand.Replace($latestBackupToken, "$targetDir\$($latestBackup.Name)")
	$restoreDBCommand = $restoreDBCommand.Replace($dataFileDirToken, $dataFileDir)
	$restoreDBCommand = $restoreDBCommand.Replace($logFileDirToken, $logFileDir)
		
	Echo "Running the following command on $($databaseServer):"
    Echo ""
    Echo $restoreDBCommand
    Echo ""

    Invoke-Sqlcmd -Query $restoreDBCommand -ServerInstance "$($databaseServer)" -UserName $($databaseSysAdmin) -Password $($databaseSysAdminPassword) -ErrorAction Stop -QueryTimeout 7200
	        
    # database cleanup/reset statements
	if ( $dbCleanupOrResetSQL.length -gt 0 )
	{
		Echo "Running the following command on $($databaseServer):"
		Echo ""
		Echo $dbCleanupOrResetSQL
		Echo ""
	
		Invoke-Sqlcmd -Query $dbCleanupOrResetSQL -ServerInstance "$($databaseServer)" -UserName $($databaseSysAdmin) -Password $($databaseSysAdminPassword) -ErrorAction Stop -QueryTimeout 7200
	}   
	elseif ( $dbCleanupOrResetSQLFile -and (Test-Path $dbCleanupOrResetSQLFile) )
	{
		Echo "Running the following file on $($databaseServer):"
		Echo ""
		Echo $dbCleanupOrResetSQLFile
		Echo ""
	
		Invoke-Sqlcmd -inputfile $dbCleanupOrResetSQLFile -ServerInstance "$($databaseServer)" -UserName $($databaseSysAdmin) -Password $($databaseSysAdminPassword) -ErrorAction Stop -QueryTimeout 7200		
	}
	else
	{
		Invoke-Sqlcmd -Query "IF EXISTS (SELECT 1 FROM sys.databases WHERE Name = '$($databaseName)') BEGIN ALTER DATABASE [$($databaseName)] SET SINGLE_USER WITH ROLLBACK AFTER 30; DROP DATABASE [$($databaseName)]; END;" -ServerInstance "$($databaseServer)" -UserName $($databaseSysAdmin) -Password $($databaseSysAdminPassword) -ErrorAction Stop -QueryTimeout 7200
		throw [System.IO.FileNotFoundException] "Error: sanitize file could not be found. Unsanitized db has been dropped."
	}

	# database verify statements
	if ( $dbVerifySQL.length -gt 0 )
	{
		Echo "Running the following command on $($databaseServer):"
		Echo ""
		Echo $dbVerifySQL
		Echo ""
	
		Invoke-Sqlcmd -Query $dbVerifySQL -ServerInstance "$($databaseServer)" -UserName $($databaseSysAdmin) -Password $($databaseSysAdminPassword) -ErrorAction Stop -QueryTimeout 7200
	}  
	
	# remove the temp copy of the prod db
	Echo "Removing $($targetDir)\$($latestBackup.Name) ..."
	$path = "$($targetDir)\$($latestBackup.Name)"
	Remove-Item -Path $path
	
	$backupDBCommand = $backupDBCommand.Replace($dbNameToken, $databaseName)
	$backupDBCommand = $backupDBCommand.Replace($backupFileNameToken, $backupFileName)
	
	Echo "Running the following command on $($databaseServer):"
    Echo ""
    Echo $backupDBCommand
    Echo ""
	
	# produce the sanitized backup
	Invoke-Sqlcmd -Query $backupDBCommand -ServerInstance "$($databaseServer)" -UserName $($databaseSysAdmin) -Password $($databaseSysAdminPassword) -ErrorAction Stop -QueryTimeout 7200

	# copy the sanitized db to the fileshare
	# establish a connection with the credentials
	Echo "$(Get-Date): Connecting to remote file share $remoteFileShareToCopyTo, please wait..."
	
	# this may print warnings if the network share is already mapped but under a different user
	& net use $remoteFileShareToCopyTo /user:$domain\$username "$password"
	
	Echo "$(Get-Date): Copying $backupFileName to remote file share $remoteFileShareToCopyTo, please wait..."
	
	$retryCount = 0
	
	while ( $retryCount -lt 5 )
	{
		try
		{
			Copy-Item "$($backupFileName)" "$($remoteFileShareToCopyTo)"
			break
		}
		catch
		{
			$errorMessage = $_.Exception.Message
			Echo "$(Get-Date): Error occurred: `n`r$errorMessage"
			Start-Sleep -Seconds 120
			$retryCount += 1
			Echo "$(Get-Date): Retrying..."
		}
	}
}
catch
{
    $errorMessage = $_.Exception.Message
	# NOTE: If the emails fail with the error 'Unable to connect to remote server' it is likely because of anti-virus access protection settings.
    Send-MailMessage -From "$fromEmailAddress" -To "$toEmailAddress" -Subject "$databaseName database restoration and sanitization failed on $env:computername while running $PSCommandPath" -Body "Error message: `n`r$errorMessage" -SmtpServer $smtpServer
    Echo "$(Get-Date): Error occurred: `n`r$errorMessage"
    Exit(-1)
}

$timestamp = Get-Date -Format o | foreach {$_ -replace ":", "."}
Echo "Done at $timestamp"