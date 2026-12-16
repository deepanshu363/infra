USE [Radar]
GO

SET ANSI_NULLS ON
GO

SET QUOTED_IDENTIFIER ON
GO

CREATE OR ALTER VIEW [dbo].[V_HighLevelBuildReportsForComponent]
AS
SELECT br.BuildRecordID,
	-- Here we add the package number as a DECIMAL fraction to br.BuildNumber
	-- This allows to do math on this column, which was impossible when previously it was a VARCHAR.
	-- Wrapping the values in ISNULL() makes sure that both SQL server
	-- and Visual Studio see the data type as not nullable.
	CASE
		WHEN br.PackageNumber IS NULL OR br.PackageNumber = ''
		THEN ISNULL(CAST(br.BuildNumber AS DECIMAL), 0)
		ELSE ISNULL(CAST(br.BuildNumber AS DECIMAL) + (CAST(br.PackageNumber AS DECIMAL) / 10000), 0)
	END AS [Number],
	br.Type,
	br.Branch,
	br.ComponentID,
	bm.BuildMilestoneName as Milestone,
	br.BuildResult as [Status],
	br.CreatedOn AS Created,
	br.OpenProjectDefects AS OpenDefects,
	br.BuildSystemJobName AS JobName,
	com.ComponentVersion As ComponentVersion,
	comConf.Id As ComponentConfigID,
	-- if there are any coverity results with the current BuildRecordId,
	-- return the unique count of Cid from the coverity failures tabsle,
	-- otherwise return null.
	-- this allows to differentiate between coverity not executed and 0 coverity failures
	CASE
		WHEN EXISTS(SELECT 1 FROM CoverityResults cr WHERE cr.BuildRecordId = br.BuildRecordID)
		THEN (
			SELECT COUNT(DISTINCT cf.Cid)
			FROM CoverityResults cr
			INNER JOIN CoverityFailures cf ON cr.CoverityResultId = cf.CoverityResultId
			WHERE cr.BuildRecordId = br.BuildRecordID
		)
		ELSE NULL
	END AS CoverityDefects,
	( select sum(vr.FailureCount) from dbo.VerDirResults vr where vr.BuildRecordId = br.BuildRecordID) AS VerdirFailures,
	(
		SELECT COUNT(1)
		FROM dbo.CodeCoverageResults cc
		WHERE cc.BuildRecordId = br.BuildRecordID
	) AS CoverageScans,
	(
		SELECT COUNT(1)
		FROM dbo.ProtexResults pr
		WHERE pr.BuildRecordId = br.BuildRecordID
	) AS ProtexScans,
	-- group the test records by their result
	-- and sort using a custom function
	-- return the result in the top row
	(
		SELECT TOP 1 UPPER(tr.result)
		FROM TestRecords tr
		WHERE BuildRecordId = br.BuildRecordID
		GROUP BY tr.result
		ORDER BY CASE WHEN LOWER(tr.result) = 'failed' THEN 1
			WHEN LOWER(tr.result) = 'pending' THEN 2
			WHEN LOWER(tr.result) = 'passed' THEN 3
			ELSE 4
		END ASC
	) AS TestResult,
	-- group the interop test records by their result
	-- and sort using a custom function
	-- return the result in the top row
	(
		SELECT TOP 1 UPPER(itr.result)
		FROM InterOpTestRecord itr
		WHERE BuildRecordId = br.BuildRecordID
		GROUP BY itr.result
		ORDER BY CASE WHEN LOWER(itr.result) = 'failed' THEN 1
			WHEN LOWER(itr.result) = 'pending' THEN 2
			WHEN LOWER(itr.result) = 'passed' THEN 3
			ELSE 4
		END ASC
	) AS InteropResult,
	(
		SELECT COUNT(1)
		FROM dbo.QwietAiScan qs
		WHERE qs.BuildRecordId = br.BuildRecordID
	) AS QwietAiScans
FROM dbo.BuildRecords AS br
INNER JOIN dbo.BuildMilestones AS bm ON bm.BuildMilestoneId = br.BuildMilestone
INNER JOIN dbo.Components AS com ON com.ComponentID = br.ComponentID
INNER JOIN dbo.ComponentConfig AS comConf ON comConf.Id = com.ComponentConfigId
WHERE com.Active = 1 AND comConf.Active =1

GO
