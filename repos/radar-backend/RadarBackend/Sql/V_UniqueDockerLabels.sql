USE [Radar]
GO

SET ANSI_NULLS ON
GO

SET QUOTED_IDENTIFIER ON
GO

/*
 This view and corresponding index below ensure that if a label is defined globally,
 this label cannot be used for a dedicated product. It also allows for multiple
 products to have different docker images that map to the same label.
 */
CREATE OR ALTER VIEW [dbo].[V_UniqueDockerLabels]
WITH SCHEMABINDING
AS
    SELECT [Label], CASE WHEN [ProductId] IS NULL THEN [Id] ELSE 0 END AS [Uniq], COUNT_BIG(*) AS COUNT
    FROM dbo.DockerImages
    INNER JOIN dbo.DockerLabels
    ON [Id] = [DockerImageId]
    GROUP BY [Label], CASE WHEN [ProductId] IS NULL THEN [Id] ELSE 0 END
GO
