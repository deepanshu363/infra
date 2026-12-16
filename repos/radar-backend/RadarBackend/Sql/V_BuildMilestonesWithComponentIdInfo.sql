USE [Radar]
GO

SET ANSI_NULLS ON
GO

SET QUOTED_IDENTIFIER ON
GO


CREATE OR ALTER VIEW [dbo].[V_BuildMilestonesWithComponentIdInfo]
AS
    SELECT BuildMilestoneId, BuildMilestoneName, ComponentId
        FROM
            (SELECT F.BuildMilestoneName, F.BuildMilestoneId, E.ComponentId
            FROM [Radar].[dbo].[BuildMilestonesRecord] G
            LEFT JOIN [Radar].dbo.BuildRecords E ON G.BuildRecordId = E.BuildRecordID
            INNER JOIN [Radar].dbo.BuildMilestones F ON F.BuildMilestoneId = G.NewBuildMilestoneId
            WHERE E.BuildRecordID IN (
                SELECT D.BuildRecordID
                FROM
                    (SELECT DISTINCT Z.BuildRecordID, A.NewBuildMilestoneId, C.BuildMilestoneId
                    FROM [Radar].[dbo].[BuildMilestonesRecord] A
                    LEFT JOIN [Radar].dbo.BuildRecords Z ON A.BuildRecordId = Z.BuildRecordID
                    LEFT JOIN [Radar].dbo.Components B ON Z.ComponentID = B.ComponentID
                    INNER JOIN [Radar].dbo.BuildMilestones C ON C.BuildMilestoneId = A.NewBuildMilestoneId
                    WHERE C.PromotionState >= 20 AND C.BuildMilestoneName NOT LIKE '%FAILED' AND C.BuildMilestoneName NOT LIKE '%IN-PROGRESS'
                    ) D
                GROUP BY D.BuildRecordID
            ) AND F.PromotionState >= 20 AND F.BuildMilestoneName NOT LIKE '%FAILED' AND F.BuildMilestoneName NOT LIKE '%IN-PROGRESS'
        ) J
        GROUP BY BuildMilestoneName, BuildMilestoneId, ComponentId
GO
