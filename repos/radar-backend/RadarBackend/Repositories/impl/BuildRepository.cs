using System.Linq.Expressions;
using Microsoft.Data.SqlClient;
using Microsoft.EntityFrameworkCore;
using RadarBackend.Configuration;
using RadarBackend.Data;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Repositories.impl
{
    public class BuildRepository(IRadarConfiguration radarConfiguration, TimeProvider timeProvider, BaseContext context) : IBuildRepository
    {
        /// <summary>
        /// Update build record with artifactory url
        /// </summary>
        /// <param name="model">The artifactory url model</param>
        /// <param name="artifactoryInstanceId">The id of the artifactory instance</param>
        /// <param name="createdBy">The user id that set the url</param>
        public void SetArtifactoryUrl(ArtifactoryUrlModel model, int artifactoryInstanceId, int createdBy)
        {
            var record = context.BuildRecords.Single(br => br.BuildRecordId == model.BuildRecordID);
            context.BuildArtifactArtifactories.Add(
                new BuildArtifactArtifactory
                {
                    BuildRecordId = model.BuildRecordID,
                    ArtifactoryBuildUrl = model.ArtifactoryBuildURL,
                    ArtifactoryInstanceId = artifactoryInstanceId,
                    ArtifactsRoot = model.ArtifactsRoot,
                    ArtifactoryUrl = model.ArtifactoryURL,
                    CreatedBy = createdBy,
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
            context.SaveChanges();
        }

        /// <summary>
        /// Get the id of a build step in the database.
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="name">The step name</param>
        /// <returns>The id if the build step exists, 0 otherwise.</returns>
        public int GetBuildStepId(int buildRecordId, string name) =>
            context
                .BuildSteps.AsNoTracking()
                .Where(bs => bs.BuildRecordId == buildRecordId && bs.StepName == name)
                .Select(s => s.BuildStepId)
                .SingleOrDefault();

        /// <summary>
        /// Create a new build step record
        /// </summary>
        /// <param name="model">The new build step record to be created</param>
        public void CreateBuildStep(BuildStepModel model)
        {
            context.BuildSteps.Add(
                new BuildStep
                {
                    BuildRecordId = model.BuildRecordID,
                    StepName = model.StepName,
                    StepResult = model.StepResult,
                    TimeStamp = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
            context.SaveChanges();
        }

        /// <summary>
        /// Update the result for an existing build step.
        /// </summary>
        /// <param name="id">The build step id</param>
        /// <param name="result">The new result</param>
        public void UpdateBuildStep(int id, string result)
        {
            var step = context.BuildSteps.Single(bs => bs.BuildStepId == id);
            step.StepResult = result;
            context.SaveChanges();
        }

        public int? GetBuildMilestoneId(string buildMilestoneName)
        {
            return context
                .BuildMilestones.AsNoTracking()
                .SingleOrDefault(bm => bm.BuildMilestoneName.ToLower() == buildMilestoneName.ToLower())
                ?.BuildMilestoneId;
        }

        /// <summary>
        /// Lookup the name of a build milestone in the database, given it's ID
        /// </summary>
        /// <param name="buildMilestoneId">The ID of the build milestone</param>
        /// <returns>The name of the given build milestone in the database</returns>
        public string GetBuildMilestoneName(int buildMilestoneId)
        {
            return context
                .BuildMilestones.AsNoTracking()
                .SingleOrDefault(bm => bm.BuildMilestoneId == buildMilestoneId)
                ?.BuildMilestoneName;
        }

        /// <summary>
        /// Lookup the promotion state of a build milestone in the database, given it's ID
        /// </summary>
        /// <param name="buildMilestoneId">The ID of the build milestone</param>
        /// <returns>The promotion state of the given build milestone in the database</returns>
        public int? GetBuildMilestonePromotionState(int buildMilestoneId)
        {
            return context.BuildMilestones.AsNoTracking().SingleOrDefault(bm => bm.BuildMilestoneId == buildMilestoneId)?.PromotionState;
        }

        /// <summary>
        /// Get a Build Record by Build Record Id
        /// </summary>
        /// <param name="buildRecordId">The Id of the record</param>
        /// <returns>The Build Record that matches the build record Id</returns>
        public BuildRecord? GetBuildRecordByBuildRecordId(int buildRecordId)
        {
            return context
                .BuildRecords.AsNoTracking()
                .Include(b => b.Boms)
                .Include(b => b.BuildArtifactArtifactory)
                .Include(b => b.BuildMilestoneNavigation)
                .SingleOrDefault(br => br.BuildRecordId == buildRecordId);
        }

        /// <summary>
        /// Create a new build milestone record
        /// </summary>
        /// <param name="milestone">The new build milestone record to be created</param>
        /// <param name="updatedBy">The User Id of the user updating the record</param>
        public int CreateBuildMilestone(BuildMilestonesRecord milestone, int updatedBy)
        {
            context.BuildMilestonesRecords.Add(milestone);
            //Also update current build milestone
            var record = context.BuildRecords.Single(br => br.BuildRecordId == milestone.BuildRecordId);
            record.BuildMilestone = milestone.NewBuildMilestoneId;
            record.UpdatedBy = updatedBy;
            record.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();
            return milestone.BuildMilestonesRecordId;
        }

        /// <summary>
        /// Update build record with result
        /// </summary>
        /// <param name="buildRecordId">The id of the record to be updated</param>
        /// <param name="buildResult">The result for the build record</param>
        /// <param name="updatedBy">The User ID of the User updating the Record</param>
        public void UpdateBuildWithResult(int buildRecordId, string buildResult, int updatedBy)
        {
            var record = context.BuildRecords.Single(br => br.BuildRecordId == buildRecordId);
            record.BuildResult = buildResult;
            record.UpdatedBy = updatedBy;
            record.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();
        }

        /// <summary>
        /// Gets all active build milestones
        /// </summary>
        /// <param name="minPromotionState">(Optional) The minimum promotion state of the milestones</param>
        /// <returns>A list of active build milestones</returns>
        public IEnumerable<BuildMilestone> GetActiveBuildMilestones(int? minPromotionState)
        {
            return context
                .BuildMilestones.AsNoTracking()
                .Where(bm => bm.Active == 1 && bm.PromotionState >= (minPromotionState ?? 0))
                .ToList();
        }

        /// <summary>
        /// Gets the build milestone history
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A list of all build milestones related to the build record id</returns>
        public IEnumerable<FlatBuildMilestoneRecord> GetBuildMilestoneHistory(int buildRecordId)
        {
            return (
                from MilestoneRecord in context.BuildMilestonesRecords.AsNoTracking()
                join PreviousMilestone in context.BuildMilestones.AsNoTracking()
                    on MilestoneRecord.PreviousBuildMilestoneId equals PreviousMilestone.BuildMilestoneId
                join NewMilestone in context.BuildMilestones.AsNoTracking()
                    on MilestoneRecord.NewBuildMilestoneId equals NewMilestone.BuildMilestoneId

                join BuildMilestonesAction in context.BuildMilestonesActions.AsNoTracking()
                    on MilestoneRecord.BuildMilestonesRecordId equals BuildMilestonesAction.BuildMilestonesRecordId
                    into Join1
                from BuildMilestonesAction in Join1.DefaultIfEmpty()

                join BuildRecord in context.BuildRecords.AsNoTracking()
                    on MilestoneRecord.BuildRecordId equals BuildRecord.BuildRecordId
                    into Join2
                from BuildRecord in Join2.DefaultIfEmpty()

                join Product in context.Products.AsNoTracking() on BuildRecord.ProductId equals Product.ProductId into Join3
                from Product in Join3.DefaultIfEmpty()

                join Component in context.Components.AsNoTracking() on BuildRecord.ComponentId equals Component.ComponentId into Join4
                from Component in Join4.DefaultIfEmpty()

                join Config in context.ComponentConfigs.AsNoTracking() on Component.ComponentConfigId equals Config.Id into Join5
                from Config in Join5.DefaultIfEmpty()

                where MilestoneRecord.BuildRecordId == buildRecordId
                select new FlatBuildMilestoneRecord
                {
                    MilestoneRecord = MilestoneRecord,
                    PreviousMilestone = PreviousMilestone,
                    NewMilestone = NewMilestone,
                    Action = BuildMilestonesAction,
                    BuildRecord = BuildRecord,
                    Product = Product,
                    Component = Component,
                    Config = Config,
                }
            ).ToList();
        }

        /// <summary>
        /// Gets a build milestone by id.
        /// </summary>
        /// <param name="id">The build milestone id</param>
        /// <returns>The build milestone record</returns>
        public BuildMilestone GetBuildMilestoneById(int id)
        {
            return context.BuildMilestones.AsNoTracking().Single(bm => bm.BuildMilestoneId == id);
        }

        /// <summary>
        /// Gets all active build milestones which are above a level or repeatable
        /// </summary>
        /// <param name="predicate">The filter to apply to the list of milestones</param>
        /// <returns>A list of build milestones</returns>
        public IEnumerable<FlatBuildMilestone> GetAllowedBuildMilestoneProgressions(Expression<Func<FlatBuildMilestone, bool>> predicate)
        {
            return (
                from BuildMilestone in context.BuildMilestones.AsNoTracking()
                from MilestoneActionConfig in context
                    .MilestoneActionConfigs.AsNoTracking()
                    .Where(ac => BuildMilestone.PromotionState >= ac.MinPromotionState)
                    .DefaultIfEmpty()
                select new FlatBuildMilestone { BuildMilestone = BuildMilestone, MilestoneActionConfig = MilestoneActionConfig }
            )
                .Where(predicate)
                .ToList();
        }

        private IQueryable<BuildRecord> FlatBuildRecords()
        {
            return context
                .BuildRecords.AsNoTracking()
                .Include(b => b.Boms)
                .Include(b => b.Component)
                    .ThenInclude(c => c.ComponentConfig)
                .AsSplitQuery()
                .Include(b => b.Product)
                .Include(b => b.BuildMilestoneNavigation)
                .Include(b => b.BuildArtifactArtifactory)
                    .ThenInclude(a => a.ArtifactoryInstance)
                .AsSplitQuery()
                .Include(b => b.BuildArtifactFileshare)
                .Include(b => b.BuildSteps)
                .Include(b => b.WhitelistingStatusNavigation);
        }

        /// <summary>
        /// Gets a build record
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A build record</returns>
        public FlatBuildRecord? GetBuildRecord(int buildRecordId)
        {
            return GetFlatBuild(FlatBuildRecords().SingleOrDefault(b => b.BuildRecordId == buildRecordId));
        }

        /// <summary>
        /// Gets a build record by component and build number
        /// </summary>
        /// <param name="componentId">The component id</param>
        /// <param name="buildNumber">The build number</param>
        /// <param name="packageNumber">The package number (Optional)</param>
        /// <param name="types">The types</param>
        /// <returns>A build record</returns>
        public FlatBuildRecord? GetBuildRecord(int componentId, int? buildNumber, int? packageNumber, IEnumerable<string> types)
        {
            // If a package number is provided, then match it exactly.
            // If a package number is not provided, then return the build with the highest package number.
            var build = (
                from b in FlatBuildRecords()
                where
                    b.ComponentId == componentId
                    && b.BuildNumber == buildNumber
                    && types.Contains(b.Type)
                    && (packageNumber == null || (b.PackageNumber ?? 0) == packageNumber)
                orderby (b.PackageNumber == null ? 0 : b.PackageNumber) descending, b.BuildRecordId descending
                select b
            ).FirstOrDefault();
            return GetFlatBuild(build);
        }

        /// <summary>
        /// Get the next build number
        /// </summary>
        /// <param name="componentId">The component id</param>
        /// <returns>The next build number</returns>
        public int GetNextBuildNumber(int componentId)
        {
            // Get the highest build number for component and add 1
            var max = context.BuildRecords.AsNoTracking().Where(br => br.ComponentId == componentId).Max(br => (int?)br.BuildNumber) ?? 0;
            return 1 + max;
        }

        public BuildRecord? GetBuildRecordByTaxonomyBuildNumberBranch(int productId, int componentId, string buildNumber, string branch)
        {
            return (
                from b in context.BuildRecords.AsNoTracking().Include(b => b.BuildParameters).Include(b => b.BuildMilestonesRecords)
                where
                    b.ProductId == productId
                    && b.ComponentId == componentId
                    && b.BuildNumber + (b.Type == "Package" || b.Type == "BuildAndPackage" ? "." + b.PackageNumber : "") == buildNumber
                    && b.Branch.ToLower() == branch.ToLower()
                select b
            ).SingleOrDefault();
        }

        public int SaveBuildRecord(BuildRecord newBuildRecord)
        {
            // Insert the new build record
            context.BuildRecords.Add(newBuildRecord);
            context.SaveChanges();
            return newBuildRecord.BuildRecordId;
        }

        public BuildRecord GetLatestBuildRecordByComponentProduct(int productId, int componentId, int milestoneId)
        {
            return context
                .BuildRecords.AsNoTracking()
                .Where(b => b.ProductId == productId && b.ComponentId == componentId && b.BuildMilestone == milestoneId)
                .OrderByDescending(b => b.BuildNumber)
                .ThenByDescending(br => br.PackageNumber)
                .FirstOrDefault();
        }

        /// <summary>
        /// Create build message records in the database
        /// </summary>
        /// <param name="model">The build logs</param>
        public void CreateBuildLog(BuildLogModel model)
        {
            context.BuildLogs.AddRange(
                model.Messages.Select(m => new BuildLog
                {
                    BuildRecordId = model.BuildRecordId,
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                    Level = m.Level,
                    Message = m.Message,
                    Service = m.Service,
                    Stage = m.Stage,
                    Type = m.Type,
                })
            );
            context.SaveChanges();
        }

        /// <summary>
        /// Get recent builds by component
        /// </summary>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <param name="jobTypes">The job types</param>
        /// <param name="branch">The branch name</param>
        /// <param name="buildNumber">The build number</param>
        /// <param name="packageNumber">The package number</param>
        /// <param name="onlyMaxPackage">Only return the packages with the higest number</param>
        /// <param name="milestoneId">The build milestone ID</param>
        /// <param name="milestoneHistory">The build milestone ID history</param>
        /// <param name="promotionState">The promotion state</param>
        /// <param name="exactPromotionState">Returns exact promotion state matches instead of minimum promotion state matches</param>
        /// <param name="limit">The maximum number of builds</param>
        /// <returns>A list of build records</returns>
        public IEnumerable<VBuildRecordWithComponentAndMilestoneInfo> GetBuildRecords(
            string componentName,
            string componentVersion,
            IEnumerable<string> jobTypes,
            string branch,
            int? buildNumber,
            int? packageNumber,
            bool onlyMaxPackage,
            int milestoneId,
            bool milestoneHistory,
            int? promotionState,
            bool exactPromotionState,
            int? limit
        )
        {
            // Oh god, please forgive me for the sins I committed below. I swear I tried to write
            // code that compiles and makes any sense whatsoever, but my knees are too weak and
            // I just couldn't overcome ef core's inability to perform a sort after a group by.
            // One would think that it's something trivial, yet here we are hand crafting sql
            // like it's 1994. Anyway this function is broken in production and teams are
            // blocked from running their builds and integration, so something must be done...
            //
            // I pray that the day will come when we will be able to revert the commit that birthed
            // this monstruosity into existence. I'm guessing that we will first need to upgrade to
            // ef core 10, but who knows.
            //
            // See also:
            // - https://jira.trellix.com/browse/PDSBUIL-3457
            // - https://hackernoon.com/ef-9-has-a-bug-related-to-groupby-usage-groupby-throwing-an-exception

            var parameters = new List<SqlParameter>();

            var typesClause = "Type IN (" + string.Join(", ", jobTypes.Select((_, index) => $"@Type{index}")) + ") ";
            parameters.AddRange(jobTypes.Select((t, index) => new SqlParameter($"@Type{index}", t)));

            var limitClause = limit.HasValue ? $" TOP({limit})" : string.Empty;
            var sql = $"SELECT {limitClause} t.* FROM [V_BuildRecordWithComponentAndMilestoneInfo] t ";

            if (packageNumber == null && onlyMaxPackage)
            {
                sql += $"""
                        LEFT JOIN(
                            SELECT
                                ComponentId,
                                BuildNumber,
                                MAX(PackageNumber) AS MaxPackageNumber
                            FROM
                                [V_BuildRecordWithComponentAndMilestoneInfo]
                            WHERE {typesClause}
                            GROUP BY
                                ComponentId, BuildNumber
                        ) AS mp ON t.ComponentId = mp.ComponentId
                               AND t.BuildNumber = mp.BuildNumber
                        WHERE
                            ((t.PackageNumber = mp.MaxPackageNumber) OR (t.PackageNumber IS NULL AND mp.MaxPackageNumber IS NULL))
                            AND
                    """;
            }
            else
            {
                sql += " WHERE ";
            }

            sql += " t.ComponentName = @ComponentName ";
            parameters.Add(new SqlParameter("@ComponentName", componentName));

            sql += " AND t." + typesClause;

            if (componentVersion != null)
            {
                sql += " AND t.ComponentVersion = @ComponentVersion ";
                parameters.Add(new SqlParameter("@ComponentVersion", componentVersion));
            }

            if (!string.IsNullOrEmpty(branch))
            {
                sql += " AND t.Branch = @Branch ";
                parameters.Add(new SqlParameter("@Branch", branch));
            }

            if (promotionState != null)
            {
                if (exactPromotionState)
                {
                    sql += " AND t.PromotionState = @PromotionState ";
                }
                else
                {
                    sql += " AND t.PromotionState >= @PromotionState ";
                }
                parameters.Add(new SqlParameter("@PromotionState", promotionState));
            }
            if (milestoneId > 0)
            {
                if (milestoneHistory)
                {
                    // If milestoneHistory is true and milestoneId is provided, returned builds must have been at the requested milestone state
                    sql +=
                        " AND EXISTS (SELECT 1 FROM BuildMilestonesRecord bmr WHERE bmr.BuildRecordId = t.BuildRecordId AND bmr.NewBuildMilestoneId = @BuildMilestoneId) ";
                }
                else
                {
                    // If milestoneHistory is false and milestoneId is provided, returned builds must be currently at the requested milestone
                    sql += " AND t.BuildMilestoneId = @BuildMilestoneId ";
                }
                parameters.Add(new SqlParameter("@BuildMilestoneId", milestoneId));
            }

            if (buildNumber != null)
            {
                sql += " AND t.BuildNumber = @BuildNumber ";
                parameters.Add(new SqlParameter("@BuildNumber", buildNumber));
            }

            if (packageNumber != null)
            {
                // If a package number is specified - match it exactly
                sql += " AND t.PackageNumber = @PackageNumber ";
                parameters.Add(new SqlParameter("@PackageNumber", packageNumber));
            }

            sql += " ORDER BY t.BuildRecordId DESC";
            return context.VBuildRecordWithComponentAndMilestoneInfos.FromSqlRaw(sql, parameters.ToArray()).ToList();
        }

        /// <summary>
        /// Get builds by component
        /// </summary>
        /// <param name="promotionState">The build promotion state</param>
        /// <param name="minutes">The minutes ago that a build was promoted</param>
        /// <param name="types">The job types</param>
        /// <returns>A list of build records</returns>
        public IEnumerable<VBuildRecordWithComponentAndMilestoneInfo> GetLatestPromotedBuilds(
            int promotionState,
            int minutes,
            IEnumerable<string> types
        )
        {
            var query = (
                from bmr in context.BuildMilestonesRecords.AsNoTracking()
                join b in context.VBuildRecordWithComponentAndMilestoneInfos.AsNoTracking() on bmr.BuildRecordId equals b.BuildRecordId
                where
                    bmr.CreatedOn >= timeProvider.GetUtcNow().UtcDateTime.AddMinutes(-minutes)
                    && b.PromotionState >= promotionState
                    && types.Contains(b.Type)
                group b by b.BuildNumber into grp
                select grp.OrderByDescending(g => g.BuildRecordId).FirstOrDefault()
            );
            return query.Distinct().AsEnumerable().OrderByDescending(b => b.BuildRecordId).ToList();
        }

        /// <summary>
        /// Get most recent build milestones
        /// </summary>
        /// <param name="minutes">The minutes ago that a build was promoted</param>
        /// <param name="types">The job types</param>
        /// <returns>A list of build records</returns>
        public IEnumerable<VBuildRecordWithComponentAndMilestoneInfo> GetLatestBuildMilestones(int minutes, IEnumerable<string> types)
        {
            var result = GetLatestPromotedBuilds(0, minutes, types);
            return result;
        }

        /// <summary>
        /// Returns a distinct list of milestones
        /// /// </summary>
        /// <returns>List of Milestones</returns>
        public IEnumerable<BuildMilestone> GetBuildMilestones()
        {
            return context
                .BuildMilestones.AsNoTracking()
                .Where(bm =>
                    bm.PromotionState >= 20 && !bm.BuildMilestoneName.Contains("IN-PROGRESS") && !bm.BuildMilestoneName.Contains("FAILED")
                )
                .ToList();
        }

        /// <summary>
        /// Returns a distinct list of milestones per component
        /// </summary>
        /// <param name="componentId">The id of the component</param>
        /// <returns>List of Milestones</returns>
        public IEnumerable<VBuildMilestonesWithComponentIdInfo> GetBuildMilestones(int componentId)
        {
            return context.VBuildMilestonesWithComponentIdInfos.AsNoTracking().Where(v => v.ComponentId == componentId).ToList();
        }

        public BuildRecord GetBuildRecordByTaxonomyAndBuildNumber(int productId, int componentId, int? packageToBuildNumber)
        {
            return (
                from b in context.BuildRecords.AsNoTracking()
                where
                    b.ProductId == productId
                    && b.ComponentId == componentId
                    && b.BuildNumber == packageToBuildNumber
                    && (b.Type == "Build" || b.Type == "BuildAndPackage" || b.Type == "Default")
                select b
            ).FirstOrDefault();
        }

        public BuildMilestone GetBuildMilestoneByName(string name)
        {
            return context.BuildMilestones.AsNoTracking().SingleOrDefault(bm => bm.BuildMilestoneName == name);
        }

        public FlatBuildRecord? SearchBuildRecord(
            int productId,
            int componentId,
            int? buildNumber,
            string type,
            string packageType,
            int? packageNumber,
            bool useExactMilestone,
            BuildMilestone milestone,
            IEnumerable<string> types
        )
        {
            if (type.ToUpper() != "BUILD" && type.ToUpper() != "PACKAGE")
            {
                //Unrecognized type
                return null;
            }
            // Build the query
            var query = FlatBuildRecords()
                .Where(br => br.ProductId == productId && br.ComponentId == componentId && types.Contains(br.Type));
            if (buildNumber != null)
            {
                query = query.Where(br => br.BuildNumber == buildNumber);
            }
            if (useExactMilestone)
            {
                query = query.Where(br => br.BuildMilestoneNavigation.PromotionState == milestone.PromotionState);
            }
            else
            {
                query = query.Where(br => br.BuildMilestoneNavigation.PromotionState >= milestone.PromotionState);
            }
            if (type.ToUpper() == "PACKAGE")
            {
                if (packageNumber != null)
                {
                    query = query.Where(br => br.PackageNumber == packageNumber);
                }
                if (!string.IsNullOrEmpty(packageType))
                {
                    query = query.Where(br => br.PackageType == packageType);
                }
            }
            var build = query.OrderByDescending(br => br.BuildNumber).ThenByDescending(br => br.PackageNumber).FirstOrDefault();
            return GetFlatBuild(build);
        }

        public BuildRecord GetLatestBuildRecordByMilestone(int productId, int componentId, BuildMilestone milestone)
        {
            return context
                .BuildRecords.AsNoTracking()
                .Where(b =>
                    b.ComponentId == componentId
                    && b.ProductId == productId
                    && b.BuildMilestone == milestone.BuildMilestoneId
                    && (b.Type == "Build" || b.Type == "BuildAndPackage")
                )
                .OrderByDescending(b => b.BuildNumber)
                .FirstOrDefault();
        }

        /// <summary>
        /// Get builds by component
        /// </summary>
        /// <param name="component id">The component id</param>
        /// <param name="buildNumbers">The job types</param>
        /// <returns>A list of build records</returns>
        public BuildRecord GetLatestPackageByComponentAndBuildNumber(int componentId, int buildNumber)
        {
            return context
                .BuildRecords.AsNoTracking()
                .Where(b =>
                    b.ComponentId == componentId && b.BuildNumber == buildNumber && (b.Type == "Package" || b.Type == "BuildAndPackage")
                )
                .OrderByDescending(b => b.PackageNumber)
                .FirstOrDefault();
        }

        /// <summary>
        /// Get build records with component and milestone information
        /// </summary>
        /// <param name="components">The components</param>
        /// <param name="types">The job types</param>
        /// <param name="promotionState">The minimum promotion state of the builds</param>
        /// <returns>A list of build records with component and milestone information</returns>
        public IEnumerable<VBuildRecordWithComponentAndMilestoneInfo> GetBuildRecordWithComponentAndMilestoneInfos(
            IEnumerable<Component> components,
            IEnumerable<string> types,
            int promotionState
        )
        {
            var componentIds = components.Select(c => c.ComponentId).ToList();
            var result = (
                from b in context.VBuildRecordWithComponentAndMilestoneInfos.AsNoTracking()
                where b.PromotionState >= promotionState && componentIds.Contains(b.ComponentId) && types.Contains(b.Type)
                select b
            ).ToList();
            return result;
        }

        /// <summary>
        /// Move builds to a new product
        /// </summary>
        /// <param name="componentId">The component id</param>
        /// <param name="productId">The product id</param>
        /// <returns>void</returns>
        public void MoveBuildsToNewProductByComponentId(int componentId, int productId)
        {
            //Get all build records for a component and update the product
            var buildRecords = context.BuildRecords.Where(br => br.ComponentId == componentId).ToList();
            buildRecords.ForEach(br =>
            {
                br.ProductId = productId;
                br.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            });
            context.SaveChanges();
        }

        /// <summary>
        /// Update Whitelisting current status
        /// </summary>
        /// <param name="buildRecordId">The BuildRecord to update</param>
        /// <param name="status">The whitelisting status id</param>
        /// <param name="updatedBy">The Id of the user updating the record</param>
        public void UpdateWhitelistingStatus(int buildRecordId, int status, int updatedBy)
        {
            var record = context.BuildRecords.Single(br => br.BuildRecordId == buildRecordId);
            record.WhitelistingStatus = status;
            record.UpdatedBy = updatedBy;
            record.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();
        }

        /// <summary>
        /// Update number of open defects for a build
        /// </summary>
        /// <param name="buildRecordId">The BuildRecord to update</param>
        /// <param name="openProjectDefects">The number of open defects</param>
        public void UpdateBuildWithOpenProjectDefects(int buildRecordId, int openProjectDefects)
        {
            var buildRecordToUpdate = context.BuildRecords.SingleOrDefault(br => br.BuildRecordId == buildRecordId);
            if (buildRecordToUpdate == null)
            {
                throw new NotFoundException("build", buildRecordId);
            }
            buildRecordToUpdate.OpenProjectDefects = openProjectDefects;
            buildRecordToUpdate.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();
        }

        /// <summary>
        /// Permanently retains a build record.
        /// </summary>
        /// <param name="buildRecordId">The id of the build record to be updated.</param>
        /// <param name="isDependency">Whether this is a dependency or a main build record.</param>
        /// <returns>The build milestone action</returns>
        public FlatBuildMilestoneAction SetRetainPermanentlyFlag(int buildRecordId, bool isDependency)
        {
            var record = context
                .BuildRecords.Include(b => b.Boms)
                .Include(b => b.Component)
                    .ThenInclude(c => c.ComponentConfig)
                .AsSplitQuery()
                .Include(b => b.Product)
                .AsSplitQuery()
                .Where(br => br.BuildRecordId == buildRecordId)
                .SingleOrDefault();
            var buildSystems = radarConfiguration.BuildSystemsListRetainPermanentlyFlag.Split(',').ToList();
            if (record == null)
            {
                return new FlatBuildMilestoneAction
                {
                    Action = new BuildMilestonesAction
                    {
                        Name = "RetainPermanently",
                        Type = "Error",
                        Message = $"Build with id '{buildRecordId}' was not found",
                        Timestamp = timeProvider.GetUtcNow().UtcDateTime,
                    },
                };
            }

            var bom = record.Boms.SingleOrDefault();
            if (bom == null || !buildSystems.Contains(bom.BuildSystem.ToLower()))
            {
                return new FlatBuildMilestoneAction
                {
                    Action = new BuildMilestonesAction
                    {
                        Name = "RetainPermanently",
                        Type = isDependency ? "Warning" : "Error",
                        Message =
                            "The build system of this build is not in the list of systems that require the retain permanently flag to be set in Radar",
                        Timestamp = timeProvider.GetUtcNow().UtcDateTime,
                    },
                    BuildRecord = record,
                    Component = record.Component,
                    Config = record.Component.ComponentConfig,
                    Product = record.Product,
                };
            }

            if (record.CleanUpComplete == 1)
            {
                return new FlatBuildMilestoneAction
                {
                    Action = new BuildMilestonesAction
                    {
                        Name = "RetainPermanently",
                        Type = isDependency ? "Warning" : "Error",
                        Message = "Build was cleaned up",
                        Timestamp = timeProvider.GetUtcNow().UtcDateTime,
                    },
                    BuildRecord = record,
                    Component = record.Component,
                    Config = record.Component.ComponentConfig,
                    Product = record.Product,
                };
            }

            record.RetainPermanently = 1;
            record.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();

            return new FlatBuildMilestoneAction
            {
                Action = new BuildMilestonesAction
                {
                    Name = "RetainPermanently",
                    Type = "Info",
                    Message = "Successfully retained build",
                    Timestamp = timeProvider.GetUtcNow().UtcDateTime,
                },
                BuildRecord = record,
                Component = record.Component,
                Config = record.Component.ComponentConfig,
                Product = record.Product,
            };
        }

        /// <summary>
        /// Get whitelisting status by name
        /// </summary>
        /// <param name="name">The whitelisting status name</param>
        /// <returns>Whitelisting status</returns>
        public WhitelistingStatus GetWhitelistingStatusByName(string name)
        {
            return context.WhitelistingStatuses.AsNoTracking().SingleOrDefault(ws => ws.Name.ToLower() == name.ToLower());
        }

        /// <summary>
        /// Get whitelisting status for a build
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>Whitelisting status</returns>
        public WhitelistingStatus GetWhitelistingStatus(int buildRecordId)
        {
            return context
                .BuildRecords.AsNoTracking()
                .Include(i => i.WhitelistingStatusNavigation)
                .Single(b => b.BuildRecordId == buildRecordId)
                .WhitelistingStatusNavigation;
        }

        /// <summary>
        /// Create new build node
        /// </summary>
        /// <param name="node">The build node to create</param>
        /// <param name="userId">The user id</param>
        /// <returns>The id of the build node</returns>
        public int CreateBuildNode(NodeModel node, int userId)
        {
            // Increment the sequence
            var seq = context.BuildNodes.Count(bn => bn.BuildRecordId == node.BuildRecordID) + 1;
            var nowDt = timeProvider.GetUtcNow().UtcDateTime;
            var buildNode = new BuildNode
            {
                BuildRecordId = node.BuildRecordID,
                JobGuid = node.JobGuid,
                Name = node.NodeName,
                NodeLabel = node.NodeLabel,
                Seq = seq,
                GuestNodeLabel = node.GuestNodeLabel,
                GuestImage = node.GuestImage,
                CreatedBy = userId,
                CreatedOn = nowDt,
                UpdatedBy = userId,
                UpdatedOn = nowDt,
            };
            context.BuildNodes.Add(buildNode);
            context.SaveChanges();
            // Return the node id
            return buildNode.Id;
        }

        /// <summary>
        /// Get build node by id
        /// </summary>
        /// <param name="nodeId">The Build node id</param>
        /// <returns>Build node</returns>
        public BuildNode GetBuildNodeById(int nodeId)
        {
            return context.BuildNodes.AsNoTracking().Where(bn => bn.Id == nodeId).SingleOrDefault();
        }

        public IEnumerable<BuildNode> GetBuildNodesByBuildID(int buildRecordId)
        {
            return context.BuildNodes.AsNoTracking().Where(bn => bn.BuildRecordId == buildRecordId && bn.JobGuid != null);
        }

        /// <summary>
        /// Update av scan status
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="status">The av scan status</param>
        /// <param name="promotionState">The promotion state for the status</param>
        /// <param name="error">The av scan error message</param>
        public void UpdateAvScanStatus(int buildRecordId, string status, int promotionState, string error)
        {
            var buildRecord = context.BuildRecords.Single(br => br.BuildRecordId == buildRecordId);
            buildRecord.AvScanStatus = status;
            if (promotionState == 1) // started - clear the error message.
            {
                buildRecord.AvScanError = null;
            }
            else if (!string.IsNullOrEmpty(error))
            {
                buildRecord.AvScanError = error;
            }
            if (promotionState == 3) // failed, successful, positive. i.e.: the scan is over.
            {
                buildRecord.ScannedOn = timeProvider.GetUtcNow().UtcDateTime;
            }
            context.SaveChanges();
        }

        /// <summary>
        /// Update av dat version
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="version">The av dat version</param>
        public void UpdateAvDatVersion(int buildRecordId, string version)
        {
            var buildRecord = context.BuildRecords.Single(br => br.BuildRecordId == buildRecordId);
            buildRecord.AvScanDatVersion = version;
            context.SaveChanges();
        }

        /// <summary>
        /// Save a list of build parameters in the database
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="parameters">The build parameters</param>
        public void SaveBuildParameters(int buildRecordId, Dictionary<string, object> parameters)
        {
            context.BuildParameters.AddRange(
                parameters.Select(x => new BuildParameter
                {
                    BuildRecordId = buildRecordId,
                    Name = x.Key,
                    Value = x.Value.ToString(),
                })
            );
            context.SaveChanges();
        }

        /// <summary>
        /// Gets a list of Build Parameters
        /// </summary>
        /// <param name="buildRecordId">The Build record id</param>
        public IEnumerable<BuildParameter> GetBuildParameters(int buildRecordId)
        {
            return context.BuildParameters.AsNoTracking().Where(p => p.BuildRecordId == buildRecordId).ToList();
        }

        /// <summary>
        /// Returns a filtered, sorted and paginated list of builds by component config id
        /// </summary>
        /// <param name="componentConfigId">Thecomponent config id</param>
        /// <param name="request">The information necessary to filter, sort and paginate the list of builds</param>
        /// <returns>List of BuildRecords</returns>
        public IQueryable<VHighLevelBuildReportsForComponent> GetBuildsForComponent(
            int componentConfigId,
            GetBuildsByComponentModel request
        )
        {
            return context.VHighLevelBuildReportsForComponents.AsNoTracking().Where(br => br.ComponentConfigId == componentConfigId);
        }

        /// <summary>
        /// Returns a filtered, sorted and paginated list of builds by component id
        /// </summary>
        /// <param name="componentId">The component id</param>
        /// <param name="request">The information necessary to filter, sort and paginate the list of builds</param>
        /// <returns>List of BuildRecords</returns>
        public IQueryable<VHighLevelBuildReportsForComponent> GetBuildsForComponentVersion(int componentId, GetBuildsByVersionModel request)
        {
            return context.VHighLevelBuildReportsForComponents.AsNoTracking().Where(br => br.ComponentId == componentId);
        }

        /// <summary>
        /// Get a Build Record by Guid
        /// </summary>
        /// <param name="guid">The Guid of the record</param>
        /// <returns>The Build Record that matches the Guid</returns>
        public FlatBuildRecord? GetBuildByGuid(string guid)
        {
            return GetFlatBuild(FlatBuildRecords().SingleOrDefault(b => b.Guid == guid));
        }

        /// <summary>
        /// Add the responses of the actions executed as part of a milestone change
        /// </summary>
        /// <param name="id">The id of the build milestone record to update</param>
        /// <param name="responses">The action responses to add</param>
        public void AddActionsToBuildMilestone(int id, IEnumerable<BuildMilestonesAction> responses)
        {
            var record = context.BuildMilestonesRecords.Single(r => r.BuildMilestonesRecordId == id);
            foreach (var response in responses)
            {
                record.BuildMilestonesActions.Add(response);
            }
            context.SaveChanges();
        }

        /// <summary>
        /// Marks a set of build records as cleaned up
        /// </summary>
        /// <param name="buildRecordIds">The IDs of the build records to set as cleaned up</param>
        /// <param name="updatedBy">The ID of the User performing the Cleanup</param>
        public void CleanUp(int[] buildRecordIds, int updatedBy)
        {
            foreach (int id in buildRecordIds)
            {
                var buildRecord = context.BuildRecords.SingleOrDefault(br => br.BuildRecordId == id);
                if (buildRecord == null)
                {
                    throw new BuildNotFoundException(id);
                }
                buildRecord.CleanUpComplete = 1;
                buildRecord.UpdatedBy = updatedBy;
                buildRecord.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            }
            context.SaveChanges();
        }

        /// <summary>
        /// Get build record
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="componentId">The id of the component</param>
        /// <param name="buildNumber">The build number</param>
        /// <param name="packageNumber">The package number</param>
        public BuildRecord GetBuildRecord(int productId, int componentId, int buildNumber, int? packageNumber)
        {
            var records = context
                .BuildRecords.AsNoTracking()
                .Where(br => br.ProductId == productId && br.ComponentId == componentId && br.BuildNumber == buildNumber)
                .ToList();
            if (records == null || records.Count < 1)
            {
                return null;
            }
            if (packageNumber == null)
            {
                //Then we are looking for a build
                return records.SingleOrDefault(br => new List<string>() { "Default", "BuildAndPackage", "Build" }.Contains(br.Type));
            }
            else
            {
                return records.SingleOrDefault(br => br.PackageNumber == packageNumber);
            }
        }

        /// <summary>
        /// Save build data
        /// </summary>
        /// <param name="buildRecord">The build record</param>
        /// <param name="bom">The bom of the build</param>
        /// <param name="bmHistory">The list of build milestones</param>
        /// <param name="buildArtifactArtifactory">Artifacts in Artifactory related data</param>
        /// <param name="buildArtifactFileshare">Artifacts in a fileshare related data</param>
        public int SaveBuildData(
            BuildRecord buildRecord,
            Bom bom,
            IEnumerable<BuildMilestonesRecord> bmHistory,
            BuildArtifactArtifactory? buildArtifactArtifactory,
            BuildArtifactFileshare? buildArtifactFileshare
        )
        {
            context.BuildRecords.Add(buildRecord);

            context.SaveChanges();

            bom.BuildRecordId = buildRecord.BuildRecordId;
            context.Boms.Add(bom);

            if (bmHistory != null)
            {
                foreach (var bm in bmHistory)
                {
                    bm.BuildRecordId = buildRecord.BuildRecordId;
                }
                context.BuildMilestonesRecords.AddRange(bmHistory);
            }

            if (buildArtifactArtifactory != null)
            {
                buildArtifactArtifactory.BuildRecordId = buildRecord.BuildRecordId;
                context.BuildArtifactArtifactories.Add(buildArtifactArtifactory);
            }

            if (buildArtifactFileshare != null)
            {
                buildArtifactFileshare.BuildRecordId = buildRecord.BuildRecordId;
                context.BuildArtifactFileshares.Add(buildArtifactFileshare);
            }

            context.SaveChanges();

            return buildRecord.BuildRecordId;
        }

        /// <summary>
        /// Sets the S3Copied flag on a given BuildRecordID to true
        /// </summary>
        /// <param name="buildRecordId">The buildRecordId to update</param>
        /// <param name="updatedBy">The User ID updating the build Record</param>
        public void SetS3Copied(int buildRecordId, int updatedBy)
        {
            var buildRecord = context.BuildRecords.Single(br => br.BuildRecordId == buildRecordId);
            buildRecord.UpdatedBy = updatedBy;
            buildRecord.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            buildRecord.S3copied = 1;
            context.SaveChanges();
        }

        /// <summary>
        /// Whether the AV scan for a build is successful
        /// </summary>
        /// <param name="buildRecordId">The build record id to check</param>
        /// <returns>True if the AV scan is successful</returns>
        public bool IsAvScanSuccessful(int buildRecordId)
        {
            var buildRecord = context.BuildRecords.AsNoTracking().Single(br => br.BuildRecordId == buildRecordId);
            return !string.IsNullOrEmpty(buildRecord.AvScanStatus) && buildRecord.AvScanStatus.Trim().ToLower() == "successful";
        }

        /// <summary>
        /// Sets the AvScan job id on a given BuildRecordID
        /// </summary>
        /// <param name="buildRecordId">The buildRecordId to update</param>
        /// <param name="jobId">The AvScan job id</param>
        public void SetAvScanJobId(int buildRecordId, string jobId)
        {
            var buildRecord = context.BuildRecords.Single(br => br.BuildRecordId == buildRecordId);
            buildRecord.AvScanJobId = jobId;
            context.SaveChanges();
        }

        /// <summary>
        /// Gets a list of configured milestone actions on a promotion state
        /// </summary>
        /// <param name="promotionState">The promotion state</param>
        /// <returns>List of milestone actions</returns>
        public IEnumerable<MilestoneActionConfig> GetMilestoneActionConfigs(int promotionState)
        {
            return context.MilestoneActionConfigs.AsNoTracking().Where(c => c.MinPromotionState <= promotionState).ToList();
        }

        /// Get a build logs for a build record
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>List of Build logs</returns>
        public IEnumerable<BuildLog> GetBuildLogs(int buildRecordId)
        {
            return context.BuildLogs.AsNoTracking().Where(l => l.BuildRecordId == buildRecordId).ToList();
        }

        ///<summary>
        /// Get a build logs for a build record
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="comment">The build comment</param>
        public void SetComment(int buildRecordId, string comment)
        {
            var buildRecord = context.BuildRecords.Single(b => b.BuildRecordId == buildRecordId);
            buildRecord.BuildComment = comment;
            buildRecord.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();
        }

        /// <summary>
        /// This is probably a mistake.
        /// </summary>
        /// <param name="build">The build.</param>
        /// <returns>The flat build record.</returns>
        private FlatBuildRecord? GetFlatBuild(BuildRecord? build)
        {
            if (build == null)
            {
                return null;
            }
            return new FlatBuildRecord
            {
                Record = build,
                ArtifactoryInstance = build.BuildArtifactArtifactory?.ArtifactoryInstance,
                ArtifactArtifactory = build.BuildArtifactArtifactory,
                ArtifactFileshare = build.BuildArtifactFileshare,
                Bom = build.Boms.Single(),
                Component = build.Component,
                Config = build.Component.ComponentConfig,
                Milestone = build.BuildMilestoneNavigation,
                Product = build.Product,
                Steps = build.BuildSteps.ToList(),
                WhitelistingStatus = build.WhitelistingStatusNavigation,
            };
        }

        /// <summary>
        /// Returns the record of the next build relative to the reference build record id.
        /// </summary>
        /// <param name="buildRecordId">The reference build record id</param>
        /// <param name="componentId">The component to limit the search to</param>
        /// <returns>The next build record</returns>
        public BuildRecord? GetNextBuild(int buildRecordId, int componentId)
        {
            return context
                .BuildRecords.AsNoTracking()
                .Where(record => record.ComponentId == componentId && record.BuildRecordId > buildRecordId)
                .OrderBy(record => record.BuildRecordId)
                .FirstOrDefault();
        }

        /// <summary>
        /// Returns the record of the previous build relative to the reference build record id.
        /// </summary>
        /// <param name="buildRecordId">The reference build record id</param>
        /// <param name="componentId">The component to limit the search to</param>
        /// <returns>The previous build record</returns>
        public BuildRecord? GetPreviousBuild(int buildRecordId, int componentId)
        {
            return context
                .BuildRecords.AsNoTracking()
                .Where(record => record.ComponentId == componentId && record.BuildRecordId < buildRecordId)
                .OrderByDescending(record => record.BuildRecordId)
                .FirstOrDefault();
        }

        public BuildRecord? GetHighestPromotionStateBuild(int productId, int componentId)
        {
            return context
                .BuildRecords.Include(br => br.BuildMilestoneNavigation)
                .Include(br => br.BuildArtifactArtifactory)
                .Where(br => br.ProductId == productId && br.ComponentId == componentId && br.BuildMilestoneNavigation.Searchable == 1)
                .OrderByDescending(br => br.BuildMilestoneNavigation.PromotionState)
                .ThenByDescending(br => br.BuildNumber)
                .ThenByDescending(br => br.PackageNumber)
                .FirstOrDefault();
        }

        public IEnumerable<BuildRecord> CancelAllBuildsForProduct(Product p)
        {
            var builds = context
                .BuildRecords.Where(record => record.ProductId == p.ProductId && record.BuildResult == "IN_PROGRESS")
                .ToList();

            builds.ForEach(b =>
            {
                b.BuildResult = "ABORTED";
                b.BuildMilestone = GetBuildMilestoneId("BUILD ABORTED") ?? b.BuildMilestone;
                b.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            });
            context.SaveChanges();
            return builds;
        }
    }
}
