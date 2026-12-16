USE [Radar]
GO

DECLARE @Id INT;
SET @Id = (SELECT [Id] FROM [Radar].[dbo].[Groups] WHERE [Name] = 'ORBIT SERVICE ACCOUNTS');
DELETE FROM [Radar].[dbo].[GroupPermissions] WHERE [GroupId] = @Id;
INSERT INTO [dbo].[GroupPermissions] ([GroupId], [Permission], [GrantedBy], [GrantedOn])
VALUES
    (@Id, 'bomcontroller/artifactorydependency', 1, GETDATE()),
    (@Id, 'bomcontroller/bom', 1, GETDATE()),
    (@Id, 'bomcontroller/codeexport', 1, GETDATE()),
    (@Id, 'bomcontroller/ecmdependency', 1, GETDATE()),
    (@Id, 'bomcontroller/ecmmockmasterrecord', 1, GETDATE()),
    (@Id, 'bomcontroller/lockbom', 1, GETDATE()),
    (@Id, 'bomcontroller/orbitdependency', 1, GETDATE()),
    (@Id, 'bomcontroller/symboltransaction', 1, GETDATE()),
    (@Id, 'buildcontroller/antivirusdatver', 1, GETDATE()),
    (@Id, 'buildcontroller/artifactoryurl', 1, GETDATE()),
    (@Id, 'buildcontroller/avscanstatus', 1, GETDATE()),
    (@Id, 'buildcontroller/buildlog', 1, GETDATE()),
    (@Id, 'buildcontroller/buildmilestone', 1, GETDATE()),
    (@Id, 'buildcontroller/buildrecord', 1, GETDATE()),
    (@Id, 'buildcontroller/buildresult', 1, GETDATE()),
    (@Id, 'buildcontroller/buildstep', 1, GETDATE()),
    (@Id, 'buildcontroller/cleanup', 1, GETDATE()),
    (@Id, 'buildcontroller/create', 1, GETDATE()),
    (@Id, 'buildcontroller/node', 1, GETDATE()),
    (@Id, 'buildcontroller/retainbuildpermanently', 1, GETDATE()),
    (@Id, 'buildcontroller/updatewhiteliststatus', 1, GETDATE()),
    (@Id, 'buildsigningcontroller/create', 1, GETDATE()),
    (@Id, 'buildsystemjobcontroller/trigger', 1, GETDATE()),
    (@Id, 'codecoveragecontroller/codecoverageresults', 1, GETDATE()),
    (@Id, 'coveritycontroller/coverityresults', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestcaseresult', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestrecord', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestrecordresult', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestsuiteresult', 1, GETDATE()),
    (@Id, 'productcontroller/createjobsforproduct', 1, GETDATE()),
    (@Id, 'protexcontroller/protexresults', 1, GETDATE()),
    (@Id, 'provisioningcontroller/error', 1, GETDATE()),
    (@Id, 'provisioningcontroller/removeipfromserver', 1, GETDATE()),
    (@Id, 'provisioningcontroller/success', 1, GETDATE()),
    (@Id, 'testcontroller/testcaseresult', 1, GETDATE()),
    (@Id, 'testcontroller/testrecord', 1, GETDATE()),
    (@Id, 'testcontroller/testrecordresult', 1, GETDATE()),
    (@Id, 'verdircontroller/verdirresults', 1, GETDATE())
GO
