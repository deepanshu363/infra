USE [msdb]
GO

DECLARE @TargetBucket NVARCHAR(100);
DECLARE @EnvironmentName NVARCHAR(10);

-- Check the server name and set variables accordingly
IF @@SERVERNAME LIKE '%DEV%'
BEGIN
    SET @EnvironmentName = 'DEV'
    SET @TargetBucket = 'radar-dev-database-backups'
END
ELSE IF @@SERVERNAME LIKE '%QA%'
BEGIN
    SET @EnvironmentName = 'QA'
    SET @TargetBucket = 'radar-qa-database-backups'
END
ELSE IF @@SERVERNAME LIKE '%PROD%'
BEGIN
    SET @EnvironmentName = 'PROD'
    SET @TargetBucket = 'radar-prod-database-backups'
END
ELSE
BEGIN
    RAISERROR('Invalid execution environment.', 16, 1);
END

PRINT 'Deploying Job for Environment: ' + @EnvironmentName
PRINT 'Target Bucket: ' + @TargetBucket

/****** Object:  Job [Backup radar database to aws] ******/
BEGIN TRANSACTION
DECLARE @ReturnCode INT
SELECT @ReturnCode = 0
/****** Object:  JobCategory [Database Maintenance] ******/
IF NOT EXISTS (SELECT name FROM msdb.dbo.syscategories WHERE name=N'Database Maintenance' AND category_class=1)
BEGIN
EXEC @ReturnCode = msdb.dbo.sp_add_category @class=N'JOB', @type=N'LOCAL', @name=N'Database Maintenance'
IF (@@ERROR <> 0 OR @ReturnCode <> 0) GOTO QuitWithRollback

END

DECLARE @jobId BINARY(16)
EXEC @ReturnCode =  msdb.dbo.sp_add_job @job_name=N'Backup radar database to aws',
		@enabled=1,
		@notify_level_eventlog=0,
		@notify_level_email=0,
		@notify_level_netsend=0,
		@notify_level_page=0,
		@delete_level=0,
		@description=N'Backup radar database to aws',
		@category_name=N'Database Maintenance',
		@owner_login_name=N'RadarDbAdmin', @job_id = @jobId OUTPUT
IF (@@ERROR <> 0 OR @ReturnCode <> 0) GOTO QuitWithRollback
/****** Object:  Step [Create the database backup locally] ******/
EXEC @ReturnCode = msdb.dbo.sp_add_jobstep @job_id=@jobId, @step_name=N'Create the database backup locally',
		@step_id=1,
		@cmdexec_success_code=0,
		@on_success_action=3,
		@on_success_step_id=0,
		@on_fail_action=4,
		@on_fail_step_id=4,
		@retry_attempts=0,
		@retry_interval=0,
		@os_run_priority=0, @subsystem=N'TSQL',
		@command=N'BACKUP DATABASE [Radar]
TO DISK = ''C:\SqlBackups\Radar_$(ESCAPE_SQUOTE(STRTDT))_$(ESCAPE_SQUOTE(STRTTM)).bak''
WITH COMPRESSION, STATS = 10;
',
		@database_name=N'Radar',
		@flags=4
IF (@@ERROR <> 0 OR @ReturnCode <> 0) GOTO QuitWithRollback
/****** Object:  Step [Upload to AWS] ******/
DECLARE @UploadCommand NVARCHAR(MAX);
SET @UploadCommand = N'set HTTPS_PROXY=proxy.ess.gslb.entsec.com:9090& set FILENAME=Radar_$(ESCAPE_SQUOTE(STRTDT))_$(ESCAPE_SQUOTE(STRTTM)).bak& cmd /c "aws s3 cp --region us-west-2 C:\SqlBackups\%filename% s3://' + @TargetBucket + '/%filename%"';
EXEC @ReturnCode = msdb.dbo.sp_add_jobstep @job_id=@jobId, @step_name=N'Upload to AWS',
		@step_id=2,
		@cmdexec_success_code=0,
		@on_success_action=4,
		@on_success_step_id=3,
		@on_fail_action=4,
		@on_fail_step_id=4,
		@retry_attempts=0,
		@retry_interval=0,
		@os_run_priority=0, @subsystem=N'CmdExec',
		@command=@UploadCommand,
		@flags=32
IF (@@ERROR <> 0 OR @ReturnCode <> 0) GOTO QuitWithRollback
/****** Object:  Step [Clean up] ******/
EXEC @ReturnCode = msdb.dbo.sp_add_jobstep @job_id=@jobId, @step_name=N'Clean up',
		@step_id=3,
		@cmdexec_success_code=0,
		@on_success_action=1,
		@on_success_step_id=0,
		@on_fail_action=4,
		@on_fail_step_id=4,
		@retry_attempts=0,
		@retry_interval=0,
		@os_run_priority=0, @subsystem=N'CmdExec',
		@command=N'DEL C:\SqlBackups\Radar_$(ESCAPE_SQUOTE(STRTDT))_$(ESCAPE_SQUOTE(STRTTM)).bak
',
		@flags=32
IF (@@ERROR <> 0 OR @ReturnCode <> 0) GOTO QuitWithRollback
/****** Object:  Step [Failure notification step] ******/
DECLARE @EmailCommand NVARCHAR(MAX);
SET @EmailCommand = N'DECLARE @OperatorEmail NVARCHAR(100);
DECLARE @EmailSubject NVARCHAR(255);
DECLARE @EmailBody NVARCHAR(MAX);
DECLARE @JobStartTime DATETIME;

-- Get the email address from the Operator''s list.
SELECT @OperatorEmail = email_address
FROM msdb.dbo.sysoperators
WHERE name = N''RadarDevTeam'';

-- Build the email subject
SET @EmailSubject = N''🚨 Radar {{ENV}} database backup FAILED'';

-- Step 1: Get the job''s start time and store it in a variable.
SELECT TOP 1 @JobStartTime = start_execution_date
FROM msdb.dbo.sysjobactivity
WHERE job_id = $(ESCAPE_SQUOTE(JOBID))
  AND session_id = (SELECT MAX(session_id) FROM msdb.dbo.sysjobactivity)
ORDER BY start_execution_date DESC;

-- Step 2: Group the history records by step and combine their messages.
WITH AggregatedHistory AS (
    SELECT
        h.step_id,
        h.step_name,
        MIN(h.run_status) AS final_status,
        STRING_AGG(h.message, ''<br/>'') WITHIN GROUP (ORDER BY h.instance_id ASC) AS combined_message
    FROM msdb.dbo.sysjobhistory h
    WHERE
        h.job_id = $(ESCAPE_SQUOTE(JOBID))
        AND h.step_id != 0
        -- Use the variable to filter for the current run
        AND CONVERT(DATETIME, STUFF(STUFF(CAST(h.run_date AS NVARCHAR(8)), 5, 0, ''-''), 8, 0, ''-''))
          + CONVERT(DATETIME, STUFF(STUFF(RIGHT(''000000'' + CAST(h.run_time AS VARCHAR(6)), 6), 3, 0, '':''), 6, 0, '':''))
          >= @JobStartTime
    GROUP BY
        h.step_id, h.step_name
)
-- Step 3: Build the final HTML from the aggregated results.
SELECT @EmailBody = N''<h2>'' + @EmailSubject + N''</h2>'' +
    STRING_AGG(
        ''<p><b>Step '' + CAST(step_id AS VARCHAR) + '': '' + step_name + ''</b>'' +
        '' ('' +
            CASE final_status
                WHEN 0 THEN ''Failed''
                WHEN 1 THEN ''Succeeded''
                WHEN 2 THEN ''Retry''
                WHEN 3 THEN ''Canceled''
                ELSE ''Unknown''
            END
        + '')<br/>'' +
        ''<code>'' + combined_message + ''</code></p>'',
        ''''
    )
    WITHIN GROUP (ORDER BY step_id ASC)
FROM AggregatedHistory;

-- Send the email using Database Mail
EXEC msdb.dbo.sp_send_dbmail
    @profile_name = ''RadarDbBackup'',
    @recipients = @OperatorEmail,
    @subject = @EmailSubject,
    @body = @EmailBody,
    @body_format = ''HTML'';

RAISERROR(''Setting job result to failure due to previous errors.'', 16, 1);';
SET @EmailCommand = REPLACE(@EmailCommand, '{{ENV}}', @EnvironmentName);
EXEC @ReturnCode = msdb.dbo.sp_add_jobstep @job_id=@jobId, @step_name=N'Failure notification step',
		@step_id=4,
		@cmdexec_success_code=0,
		@on_success_action=1,
		@on_success_step_id=0,
		@on_fail_action=2,
		@on_fail_step_id=0,
		@retry_attempts=0,
		@retry_interval=0,
		@os_run_priority=0, @subsystem=N'TSQL',
		@command=@EmailCommand,
		@database_name=N'master',
		@flags=4
IF (@@ERROR <> 0 OR @ReturnCode <> 0) GOTO QuitWithRollback
EXEC @ReturnCode = msdb.dbo.sp_update_job @job_id = @jobId, @start_step_id = 1
IF (@@ERROR <> 0 OR @ReturnCode <> 0) GOTO QuitWithRollback
EXEC @ReturnCode = msdb.dbo.sp_add_jobschedule @job_id=@jobId, @name=N'Nightly database backup',
		@enabled=1,
		@freq_type=4,
		@freq_interval=1,
		@freq_subday_type=1,
		@freq_subday_interval=0,
		@freq_relative_interval=0,
		@freq_recurrence_factor=0,
		@active_start_date=20251009,
		@active_end_date=99991231,
		@active_start_time=0,
		@active_end_time=235959,
		@schedule_uid=N'7ccda8a8-4b43-4207-a367-992908f07773'
IF (@@ERROR <> 0 OR @ReturnCode <> 0) GOTO QuitWithRollback
EXEC @ReturnCode = msdb.dbo.sp_add_jobserver @job_id = @jobId, @server_name = N'(local)'
IF (@@ERROR <> 0 OR @ReturnCode <> 0) GOTO QuitWithRollback
COMMIT TRANSACTION
GOTO EndSave
QuitWithRollback:
    IF (@@TRANCOUNT > 0) ROLLBACK TRANSACTION
EndSave:
GO
