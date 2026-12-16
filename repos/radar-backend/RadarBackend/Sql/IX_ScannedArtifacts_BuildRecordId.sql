USE [Radar]
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE name = 'IX_ScannedArtifacts_BuildRecordId'
    AND object_id = OBJECT_ID('[dbo].[ScannedArtifacts]')
)
BEGIN
    CREATE NONCLUSTERED INDEX [IX_ScannedArtifacts_BuildRecordId] ON [dbo].[ScannedArtifacts]
    (
	    [BuildRecordId] ASC
    ) WITH (PAD_INDEX = OFF, STATISTICS_NORECOMPUTE = OFF, SORT_IN_TEMPDB = OFF, DROP_EXISTING = OFF, ONLINE = OFF, ALLOW_ROW_LOCKS = ON, ALLOW_PAGE_LOCKS = ON, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
END;
