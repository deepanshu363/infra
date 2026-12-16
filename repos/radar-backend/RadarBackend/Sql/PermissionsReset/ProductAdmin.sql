USE [Radar]
GO

DECLARE @Id INT;
SET @Id = (SELECT [Id] FROM [Radar].[dbo].[ProductGroups] WHERE [Name] = 'PRODUCT ADMIN');
DELETE FROM [Radar].[dbo].[ProductGroupPermissions] WHERE [ProductGroupId] = @Id;
INSERT INTO [dbo].[ProductGroupPermissions] ([ProductGroupId], [Permission], [GrantedBy], [GrantedOn])
VALUES
    (@Id, 'buildcontroller/artifactoryurl', 1, GETDATE()),
    (@Id, 'buildcontroller/buildmilestone', 1, GETDATE()),
    (@Id, 'buildcontroller/buildresult', 1, GETDATE()),
    (@Id, 'buildcontroller/create', 1, GETDATE()),
    (@Id, 'buildcontroller/rescheduleavscan', 1, GETDATE()),
    (@Id, 'buildcontroller/retainbuildpermanently', 1, GETDATE()),
    (@Id, 'buildcontroller/sets3copied', 1, GETDATE()),
    (@Id, 'buildcontroller/updatewhiteliststatus', 1, GETDATE()),
    (@Id, 'buildsystemjobcontroller/create', 1, GETDATE()),
    (@Id, 'buildsystemjobcontroller/delete', 1, GETDATE()),
    (@Id, 'buildsystemjobcontroller/trigger', 1, GETDATE()),
    (@Id, 'buildsystemjobcontroller/update', 1, GETDATE()),
    (@Id, 'codecoveragecontroller/codecoverageresults', 1, GETDATE()),
    (@Id, 'componentcontroller/createconfig', 1, GETDATE()),
    (@Id, 'componentcontroller/managecomponentversion', 1, GETDATE()),
    (@Id, 'componentcontroller/updateconfig', 1, GETDATE()),
    (@Id, 'credentialcontroller/create', 1, GETDATE()),
    (@Id, 'credentialcontroller/delete', 1, GETDATE()),
    (@Id, 'credentialcontroller/update', 1, GETDATE()),
    (@Id, 'dockerimagecontroller/create', 1, GETDATE()),
    (@Id, 'dockerimagecontroller/delete', 1, GETDATE()),
    (@Id, 'dockerimagecontroller/update', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestcaseresult', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestrecord', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestrecordresult', 1, GETDATE()),
    (@Id, 'interopcontroller/interoptestsuiteresult', 1, GETDATE()),
    (@Id, 'jobtriggerconfigcontroller/deletejobtriggerconfig', 1, GETDATE()),
    (@Id, 'jobtriggerconfigcontroller/editjobtriggerconfig', 1, GETDATE()),
    (@Id, 'jobtriggerconfigcontroller/jobtriggerconfig', 1, GETDATE()),
    (@Id, 'membershipcontroller/adduserstoproduct', 1, GETDATE()),
    (@Id, 'membershipcontroller/removeusersfromproduct', 1, GETDATE()),
    (@Id, 'membershipcontroller/updateproductgroupuser', 1, GETDATE()),
    (@Id, 'notificationcontroller/subscription', 1, GETDATE()),
    (@Id, 'productcontroller/favorite', 1, GETDATE()),
    (@Id, 'productcontroller/update', 1, GETDATE()),
    (@Id, 'provisioningcontroller/destroy', 1, GETDATE()),
    (@Id, 'provisioningcontroller/provision', 1, GETDATE()),
    (@Id, 'provisioningcontroller/reboot', 1, GETDATE()),
    (@Id, 'provisioningcontroller/reconfigure', 1, GETDATE()),
    (@Id, 'testcontroller/testcaseresult', 1, GETDATE()),
    (@Id, 'testcontroller/testrecord', 1, GETDATE()),
    (@Id, 'testcontroller/testrecordresult', 1, GETDATE())
GO
