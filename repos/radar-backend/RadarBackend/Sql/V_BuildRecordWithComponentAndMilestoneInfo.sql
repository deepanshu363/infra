USE [Radar]
GO

SET ANSI_NULLS ON
GO

SET QUOTED_IDENTIFIER ON
GO

CREATE OR ALTER VIEW [dbo].[V_BuildRecordWithComponentAndMilestoneInfo]
AS
  SELECT
    br.[BuildRecordID] AS BuildRecordID,
    br.[ProductID] AS ProductID,
    br.[ComponentID] AS ComponentID,
    cc.ShortName AS ComponentName,
    c.[ComponentVersion] AS ComponentVersion,
    br.[BuildNumber] AS BuildNumber,
    br.[Type] AS Type,
    br.[PackageNumber] AS PackageNumber,
    br.[PackageType] AS PackageType,
    br.[BuildSystemNumber] AS BuildSystemNumber,
    bm.[BuildMilestoneName] AS BuildMilestoneName,
    bm.[BuildMilestoneId] AS BuildMilestoneId,
    bm.[PromotionState] AS PromotionState,
    br.[Branch] AS Branch,
    br.[TimeStamp] AS TimeStamp,
    br.[BuildURL] AS BuildURL,
    a.[ArtifactoryURL] AS ArtifactoryURL,
    br.[BuildResult] AS BuildResult,
    br.[BuildComment] AS BuildComment,
    br.[OpenProjectDefects] AS OpenProjectDefects,
    br.[KickOffComment] AS KickOffComment,
    br.[UserInfo] AS UserInfo,
    br.[RetainPermanently] AS RetainPermanently,
    br.[WhitelistingStatus] AS WhitelistingStatus,
    br.[S3Copied] AS S3Copied,
    cc.[WhitelistingPromotionState] as WhitelistingPromotionState,
    p.[S3PromotionState] as S3PromotionState
  FROM
    [Radar].[dbo].[BuildRecords] br
    INNER JOIN [Radar].[dbo].[BuildMilestones] bm ON
    bm.BuildMilestoneId = br.BuildMilestone
    INNER JOIN [Radar].[dbo].[Components] c ON
    c.ComponentID = br.ComponentID
    INNER JOIN [Radar].[dbo].[ComponentConfig] cc ON
    c.ComponentConfigId = cc.Id
    INNER JOIN [Radar].[dbo].[Products] p ON
    p.ProductID = br.ProductID
    LEFT OUTER JOIN [Radar].[dbo].[BuildArtifactArtifactory] a ON
    a.BuildRecordID = br.BuildRecordID
  WHERE
    p.Active = 1 AND
    cc.Active = 1 AND
    c.Active = 1
GO
