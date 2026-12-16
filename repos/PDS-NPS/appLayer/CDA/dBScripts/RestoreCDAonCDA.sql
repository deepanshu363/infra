USE [CDA];

-- ensure the ePortalUser is the dbo
EXEC sp_change_users_login 'Update_One', 'CdaAdmin', 'CdaAdmin';
EXEC sys.sp_addrolemember 'db_owner', 'CDAAdmin';
EXEC sp_changedbowner 'ePortalUser';

-- sanitize the lease data
DELETE FROM dbo.CDALeaseExtensions;
DELETE FROM dbo.CDALeases;
UPDATE dbo.EC2Engagement SET refSolution_ID = NULL;

--Delete all User CC relationships as long as they're not cda admins
DELETE
    solutionPortalUser
FROM
    dbo.SolutionPortalUsers solutionPortalUser
WHERE
    solutionPortalUser.PortalUser_id != 2204 --CDAViewer account
AND
    solutionPortalUser.PortalUser_id
NOT IN
(
    SELECT prpu.PortalUser_id
    FROM PortalRolePortalUsers prpu
    WHERE prpu.PortalRole_RoleName = 'CDAAdmin' or prpu.PortalRole_RoleName = 'Admin'
)

DELETE FROM dbo.CloudBpsAssignments;

-- sanitize the email addresses
UPDATE dbo.PortalUsers SET Email = '_b2509@McAfee.com' WHERE PortalUsers.Id NOT IN (select prpu.PortalUser_id from PortalRolePortalUsers prpu where prpu.PortalRole_RoleName = 'CDAAdmin' or prpu.PortalRole_RoleName = 'Admin') AND PortalUsers.Id != 2204

-- ensure the CDA software components are set to RTQA by default
UPDATE dbo.CDASoftwareAssignments SET PromoState = 100 WHERE SoftwareName IN ('AASDKbld', 'InteropTool', 'MISDevTools', 'NativeRestAgent', 'TEF');

-- remove the auto-triggered test subscriptions
DELETE FROM dbo.CDATestSubscriptions;
UPDATE dbo.CDASoftwareAssignments SET triggersRuns = 0;
UPDATE dbo.Solutions SET allowTestSuiteString = 'All' WHERE isReferenceConfig = 1 AND allowTestSuiteString <> 'All';


-- disable cda automations
UPDATE dbo.CDAAutomations SET Enabled = 0

-- sanitize the JMS job data
DELETE FROM JQM.JobQueueActivity;
DELETE FROM JQM.JobQueueStep;
DELETE FROM JQM.Worker;

-- Can't use TRUNCATE on JMS.JobQueue any longer since it now has a FK referencing it
-- 2:49 duration and 2GB of tx log usage with batch size of 2000
WHILE (SELECT COUNT(1) FROM JMS.JobQueue) > 0 BEGIN; DELETE TOP (2000) FROM JMS.JobQueue; END;
TRUNCATE TABLE JMS.JobQueueData;
TRUNCATE TABLE JMS.Logging;
TRUNCATE TABLE JMS.History;
TRUNCATE TABLE JMS.Event;

UPDATE JMS.SolutionProduct SET [Trigger] = 0;

--sanitize the RM data
DELETE FROM RM.DiskStats;
DELETE FROM RM.Reservations;
DELETE FROM RM.Assignments;
DELETE FROM RM.IPReservations;
DELETE FROM RM.IPPools;
DELETE FROM RM.PodNumbers;
DELETE FROM RM.PodNumberings;
DELETE FROM RM.ActionItems;
DELETE FROM RM.NetworkESXServers;
DELETE FROM RM.Networks;
DELETE FROM RM.NetworkTypes;
DELETE FROM RM.ESXServers;
DELETE FROM RM.DataStores;
DELETE FROM RM.VCenters;
DELETE FROM RM.VCInfos;
DELETE FROM RM.Geos;
DELETE FROM RM.StoredPBJs;
DELETE FROM RM.RMConfigurations;
DELETE FROM RM.AWSResources;

-- re-add the StageRO user to MASTER
USE [MASTER];
IF NOT EXISTS (SELECT 1 FROM sys.sql_logins WHERE name = 'StageRO') BEGIN CREATE LOGIN [StageRO] WITH PASSWORD=N'Welcome2mcafee', DEFAULT_DATABASE=[master], CHECK_EXPIRATION=OFF, CHECK_POLICY=OFF;

END;
IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = 'StageRO') BEGIN CREATE USER [StageRO] FOR LOGIN [StageRO];

END;

ALTER USER [StageRO] WITH LOGIN = [StageRO];

-- Back to using CDA database
USE [CDA];
IF NOT EXISTS (SELECT 1 FROM sys.sql_logins WHERE name = 'StageRO') BEGIN CREATE LOGIN [StageRO] WITH PASSWORD=N'Welcome2mcafee', DEFAULT_DATABASE=[master], CHECK_EXPIRATION=OFF, CHECK_POLICY=OFF;

END;
IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = 'StageRO') BEGIN CREATE USER [StageRO] FOR LOGIN [StageRO];

END;

ALTER USER [StageRO] WITH DEFAULT_SCHEMA=[dbo];
ALTER ROLE [db_datareader] ADD MEMBER [StageRO];
ALTER USER [StageRO] WITH LOGIN = [StageRO];
IF EXISTS (SELECT 1 FROM sys.databases WHERE name = 'Elmah')
BEGIN
EXEC('USE [Elmah]; IF NOT EXISTS (SELECT 1 FROM sys.sql_logins WHERE name = ''StageRO'')	BEGIN CREATE LOGIN [StageRO] WITH PASSWORD=N''Welcome2mcafee'',	DEFAULT_DATABASE=[master], CHECK_EXPIRATION=OFF, CHECK_POLICY=OFF; END;	IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = ''StageRO'') BEGIN CREATE USER [StageRO] FOR LOGIN [StageRO]; END; ALTER USER [StageRO] WITH DEFAULT_SCHEMA=[dbo]; ALTER ROLE [db_datareader] ADD MEMBER [StageRO];');
END;

-- re-add the banner message for cda on cda
UPDATE dbo.StatusUpdates SET [Status] = REPLACE([Status], '<span style="font-size:medium;">CDA Portal</span>', '<span style="font-size:medium;">(CDA) </span><span style="font-size:medium;color:#cc0000;">' + CASE WHEN @@SERVERNAME LIKE 'CDASQLSTAGE%' THEN 'STAGING' ELSE 'CDA on CDA' END + '</span><span style="font-size:medium;"> Portal</span>') WHERE Enabled = 1 AND Identifier = 'cdamainbanner';UPDATE dbo.CDAAdminDefaults SET itemValue = 'false', isActive = 0 WHERE itemKey = 'cdamaintenance'; UPDATE dbo.StatusUpdates SET [Enabled] = 0 WHERE Identifier = 'cda_admin_maintenance_message';