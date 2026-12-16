USE [Radar]
GO

SET ANSI_NULLS ON
GO

SET QUOTED_IDENTIFIER ON
GO

/*
 This additional view and index make sure that
 a label can only be used once for each product.
 */
CREATE OR ALTER VIEW [dbo].[V_UniqueProductDockerLabels]
WITH SCHEMABINDING
AS
    SELECT [Label], [ProductId]
    FROM dbo.DockerImages
    INNER JOIN dbo.DockerLabels
    ON [Id] = [DockerImageId]
    WHERE [ProductId] IS NOT NULL
GO
