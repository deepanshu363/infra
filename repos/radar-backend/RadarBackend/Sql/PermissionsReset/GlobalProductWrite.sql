USE [Radar]
GO

DECLARE @Id INT;
SET @Id = (SELECT [Id] FROM [Radar].[dbo].[Groups] WHERE [Name] = 'GLOBAL PRODUCT WRITE');
DELETE FROM [Radar].[dbo].[GroupPermissions] WHERE [GroupId] = @Id;
INSERT INTO [dbo].[GroupPermissions] ([GroupId], [Permission], [GrantedBy], [GrantedOn])
VALUES
    (@Id, 'buildcontroller/artifactoryurl', 1, GETDATE()),
    (@Id, 'buildcontroller/buildmilestone', 1, GETDATE()),
    (@Id, 'buildcontroller/buildresult', 1, GETDATE()),
    (@Id, 'buildcontroller/create', 1, GETDATE()),
    (@Id, 'buildcontroller/retainbuildpermanently', 1, GETDATE()),
    (@Id, 'buildcontroller/sets3copied', 1, GETDATE()),
    (@Id, 'buildcontroller/updatewhiteliststatus', 1, GETDATE()),
    (@Id, 'codecoveragecontroller/codecoverageresults', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestcaseresult', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestrecord', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestrecordresult', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestsuiteresult', 1, GETDATE()),
    (@Id, 'testcontroller/testcaseresult', 1, GETDATE()),
    (@Id, 'testcontroller/testrecord', 1, GETDATE()),
    (@Id, 'testcontroller/testrecordresult', 1, GETDATE())
GO
