using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Output.Build;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class BuildService(
        IBackendHelper backendHelper,
        IBomRepository bomRepository,
        IBuildRepository buildRepository,
        ICodeCoverageRepository codeCoverageRepository,
        IComponentRepository componentRepository,
        ICoverityRepository coverityRepository,
        IEcmApiHelper ecmApiHelper,
        IInterOpRepository interOpRepository,
        ILogger<BuildService> logger,
        IProductRepository productRepository,
        IProvisioningRepository provisioningRepository,
        IProtexRepository protexRepository,
        IRadarConfiguration radarConfiguration,
        ISystemRepository systemRepository,
        ITableTools<VHighLevelBuildReportsForComponent, MappedHighLevelBuildReportsForComponent> tableTools,
        ITestRepository testRepository,
        IVerDirRepository verDirRepository,
        IQwietAiRepository qwietAiRepository,
        TimeProvider timeProvider
    ) : IBuildService
    {
        /// <summary>
        /// Throws if a build record does not exists.
        /// </summary>
        /// <param name="buildRecordId">The id of the build record.</param>
        public void AssertBuildRecordExists(int buildRecordId)
        {
            var build = GetBuildRecordByBuildRecordId(buildRecordId);
            if (build == null)
            {
                throw new BuildNotFoundException(buildRecordId);
            }
        }

        /// <summary>
        /// Update build record with artifactory url
        /// </summary>
        /// <param name="model">The artifactory url model</param>
        /// <param name="artifactoryInstanceId">The id of the artifactory instance</param>
        /// <param name="createdBy">The user id that set the url</param>
        public void SetArtifactoryUrl(ArtifactoryUrlModel model, int artifactoryInstanceId, int createdBy)
        {
            buildRepository.SetArtifactoryUrl(model, artifactoryInstanceId, createdBy);
        }

        /// <summary>
        /// Update a existing build step.
        /// </summary>
        /// <param name="model">The build step</param>
        public void UpdateBuildStep(BuildStepModel model)
        {
            var buildStepId = buildRepository.GetBuildStepId(model.BuildRecordID, model.StepName);
            if (buildStepId == 0)
            {
                buildRepository.CreateBuildStep(model);
            }
            else
            {
                buildRepository.UpdateBuildStep(buildStepId, model.StepResult);
            }
        }

        /// <summary>
        /// Adds a new build record in the build records table
        /// </summary>
        /// <param name="build">The build information</param>
        /// <returns>The id of the new build record</returns>
        public int AddNewBuildRecord(BuildRecordModel build, bool generateBuildNumber, bool generatePackageNumber)
        {
            var newBuildRecord = new BuildRecord();

            var productId = productRepository.GetProductId(build.Product);
            if (productId == -1)
            {
                throw new NotFoundException("product", build.Product);
            }
            else
            {
                newBuildRecord.ProductId = productId;
            }

            // Check if component config exists
            var componentConfig = componentRepository.getComponentConfigByProductIdAndName(productId, build.Component);
            if (componentConfig == null)
            {
                throw new NotFoundException("component", build.Component);
            }

            //Check if the version of the component exists
            var component = componentRepository.getComponentByConfigIdAndVersion(componentConfig.Id, build.ComponentVersion);

            //If version does not exist then create it
            if (component == null)
            {
                component = new Component
                {
                    ComponentConfigId = componentConfig.Id,
                    ComponentVersion = build.ComponentVersion,
                    ProductId = componentConfig.ProductId,
                    Active = 1,
                };
                component = componentRepository.CreateNewComponent(component).Component;
            }
            // Customer provided a next build number
            else if (generateBuildNumber && component.NextBuildNumber != null)
            {
                // Don't regenerate a build number
                generateBuildNumber = false;
                // Set next build number to the provided build number
                build.BuildNumber = component.NextBuildNumber;
                // Making sure we only use the provided next build number once
                component.NextBuildNumber = null;
                componentRepository.UpdateComponent(component);
            }

            newBuildRecord.ComponentId = component.ComponentId;
            newBuildRecord.CreatedBy = build.CreatedBy;
            newBuildRecord.UpdatedBy = build.UpdatedBy;
            build.BuildNumber = generateBuildNumber ? GetNextBuildNumber(newBuildRecord.ComponentId) : build.BuildNumber;
            build.PackageNumber = generatePackageNumber
                ? GeneratePackageNumber(newBuildRecord.ComponentId, (int)build.BuildNumber, build.Type)
                : null;

            newBuildRecord.BuildMilestone = GetBuildMilestoneId(build.BuildMilestone);
            newBuildRecord.BuildNumber = (int)build.BuildNumber;
            newBuildRecord.BuildSystemNumber = build.BuildSystemNumber;
            newBuildRecord.Branch = build.Branch;
            DateTime nowDt = timeProvider.GetUtcNow().UtcDateTime;
            newBuildRecord.TimeStamp = backendHelper.GetTimestamp(nowDt);
            newBuildRecord.CreatedOn = nowDt;
            newBuildRecord.UpdatedOn = nowDt;
            newBuildRecord.BuildUrl = build.URL;
            newBuildRecord.UserInfo = build.UserInfo;
            newBuildRecord.KickOffComment = build.KickOffComment;
            newBuildRecord.RetainPermanently = 0;
            newBuildRecord.BuildResult = "IN_PROGRESS";
            newBuildRecord.PackageNumber = build.PackageNumber;
            newBuildRecord.Type = build.Type;
            newBuildRecord.PackageType = build.PackageType;
            newBuildRecord.BuildSystemJobName = build.BuildSystemJobName;
            newBuildRecord.Guid = string.IsNullOrWhiteSpace(build.GUID) ? null : build.GUID;

            string bugTrackingProjectName = string.IsNullOrWhiteSpace(build.BugTrackingProjectName) ? null : build.BugTrackingProjectName;
            string bugTrackingProjectVersion = string.IsNullOrWhiteSpace(build.BugTrackingProjectName)
                ? null
                : build.BugTrackingProjectVersion;
            string bugTrackingComponents = string.IsNullOrWhiteSpace(build.BugTrackingProjectName) ? null : build.BugTrackingComponents;
            newBuildRecord.BugTrackingProjectName = bugTrackingProjectName;
            newBuildRecord.BugTrackingProjectVersion = bugTrackingProjectVersion;
            newBuildRecord.BugTrackingComponents = bugTrackingComponents;

            int buildRecordId = buildRepository.SaveBuildRecord(newBuildRecord);
            if (build.Parameters != null && build.Parameters.Count > 0)
            {
                buildRepository.SaveBuildParameters(buildRecordId, build.Parameters);
            }
            return buildRecordId;
        }

        /// <summary>
        /// Lookup the ID of a build milestone in the database, given it's name
        /// </summary>
        /// <param name="name">The name of the build milestone</param>
        /// <returns>The ID of the given build milestone in the database, -1 if an error occurs</returns>
        public int GetBuildMilestoneId(string name)
        {
            var id = buildRepository.GetBuildMilestoneId(name);
            if (id == null)
            {
                throw new NotFoundException("milestone", name);
            }
            return id.Value;
        }

        /// <summary>
        /// Lookup the name of a build milestone in the database, given it's ID
        /// </summary>
        /// <param name="id">The ID of the build milestone</param>
        /// <returns>The name of the given build milestone in the database</returns>
        public string GetBuildMilestoneName(int id)
        {
            var name = buildRepository.GetBuildMilestoneName(id);
            if (string.IsNullOrEmpty(name))
            {
                throw new NotFoundException("milestone", id);
            }
            return name;
        }

        /// <summary>
        /// Lookup the promotion state of a build milestone in the database, given it's ID
        /// </summary>
        /// <param name="id">The ID of the build milestone</param>
        /// <returns>The promotion state of the given build milestone in the database</returns>
        public int GetBuildMilestonePromotionState(int id)
        {
            var promotion = buildRepository.GetBuildMilestonePromotionState(id);
            if (promotion == null)
            {
                throw new NotFoundException("milestone", id);
            }
            return promotion.Value;
        }

        /// <summary>
        /// Check the we can go from one build milestone to another - you can't go backwards unless the milestone is repeatable
        /// </summary>
        /// <param name="currentBuildMilestoneId">The current build milestone</param>
        /// <param name="newBuildMileStoneId">The milestone we wish to move to</param>
        /// <returns>
        /// True if we can move to the new build milestone, false otherwise
        /// </returns>
        public bool CheckBuildMilestoneProgressionIsValid(int currentBuildMilestoneId, int newBuildMileStoneId)
        {
            var currentMilestone = buildRepository.GetBuildMilestoneById(currentBuildMilestoneId);
            var newMilestone = buildRepository.GetBuildMilestoneById(newBuildMileStoneId);
            if (
                newMilestone.BuildMilestoneLevel >= currentMilestone.BuildMilestoneLevel
                || currentMilestone.CanRepeatMilestoneLevel == newMilestone.BuildMilestoneLevel
            )
            {
                return true;
            }
            return false;
        }

        /// <summary>
        /// Format a build record in a specific format for consumption on the client
        /// </summary>
        /// <param name="productName">The product name</param>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <param name="buildNumber">The build number of the build to format</param>
        /// <param name="branch">The branch from which we are building</param>
        /// <returns>A build record in a specific format for consumption on the client</returns>
        public HighLevelBuildReportDto GetHighLevelBuildReport(
            string productName,
            string componentName,
            string componentVersion,
            string buildNumber,
            string branch
        )
        {
            // Find the build record that matches the above
            var product = productRepository.GetProductByShortName(productName);
            if (product == null)
            {
                throw new NotFoundException("product", productName);
            }
            var component = componentRepository.getComponentByProductIdAndNameAndVersion(
                product.ProductId,
                componentName,
                componentVersion
            );
            if (component == null)
            {
                throw new NotFoundException("component", componentName);
            }
            var buildRecord = buildRepository.GetBuildRecordByTaxonomyBuildNumberBranch(
                product.ProductId,
                component.ComponentId,
                buildNumber,
                branch
            );
            if (buildRecord == null)
            {
                throw new NotFoundException("build", buildNumber, "number");
            }
            var previous = buildRepository.GetPreviousBuild(buildRecord.BuildRecordId, component.ComponentId);
            var next = buildRepository.GetNextBuild(buildRecord.BuildRecordId, component.ComponentId);
            return HighLevelBuildReportDto.Create(
                product,
                buildRecord,
                previous,
                next,
                buildRepository.GetBuildMilestoneName(buildRecord.BuildMilestone),
                GetCoverityFailures(buildRecord.BuildRecordId),
                GetVerDirFailures(buildRecord.BuildRecordId),
                GetQwietAiScans(buildRecord.BuildRecordId),
                GetOverallTestResult(buildRecord.BuildRecordId),
                GetTotalCodeCoverageScansRunByBuildRecordId(buildRecord.BuildRecordId),
                GetOverallInterOpTestResult(buildRecord.BuildRecordId),
                GetTotalProtexScansRunByBuildRecordId(buildRecord.BuildRecordId),
                bomRepository.GetNumberOfUpstreamDependencies(buildRecord.BuildRecordId),
                bomRepository.GetNumberOfDownstreamDependencies(buildRecord.BuildRecordId)
            );
        }

        /// <summary>
        /// Search for particular build.
        /// </summary>
        /// <returns>Details for requested builds, null if error</returns>
        public BuildSearchResponseDto SearchLatestBuild(
            string productName,
            string componentName,
            string componentVersion,
            string milestone,
            bool useExactMilestone
        )
        {
            var response = new BuildSearchResponseDto();

            // Get build records for the given details
            int productId = productRepository.GetProductId(productName);
            int componentId = componentRepository.GetComponentId(productName, componentName, componentVersion);
            int milestoneId = GetBuildMilestoneId(milestone);

            // If UseExactMilestone is true then we just pass the latest build with the given BuildMilestone
            // Else UseExactMilestone is false we need to get the build with the highest promotion state

            BuildRecord buildRecord = useExactMilestone
                ? buildRepository.GetLatestBuildRecordByComponentProduct(productId, componentId, milestoneId)
                : buildRepository.GetHighestPromotionStateBuild(productId, componentId);

            // Ensure some records were found for the given details
            if (buildRecord == null)
            {
                logger.LogInformation(
                    $"No build records found for product '{productName}' component '{componentName} {componentVersion}'."
                );
                throw new NotFoundException();
            }

            response.BuildRecordId = buildRecord.BuildRecordId;
            response.BuildNumber = buildRecord.BuildNumber;
            response.ArtifactoryUrl = buildRecord.BuildArtifactArtifactory?.ArtifactoryUrl;

            return response;
        }

        /// <summary>
        /// Queries the CMDB API to get the master record ID of the mocked record in ECM for this Build Record ID
        /// </summary>
        /// <param name="buildRecordId">The Build Record ID</param>
        /// <returns>The list of master record IDs of the mocked record in ECM for this Build Record ID</returns>
        public IEnumerable<int> GetEcmMockMasterRecordId(int buildRecordId)
        {
            return bomRepository.GetEcmMockMasterRecordIds(buildRecordId);
        }

        /// <summary>
        /// Uses the ECM URL interface to update the 'Build Status' (Build Milestone) of a Build in ECM
        /// Used to keep 'mock' records in sync in ECM with changes in Orbit/Radar
        /// </summary>
        /// <param name="ecmMasterRecordId">The record ID of the record in ECM</param>
        /// <param name="milestone">The value to update the milestone to</param>
        /// <param name="comment">The comment to include on the update</param>
        public void UpdateEcmBuildMilestone(string ecmMasterRecordId, string milestone, string comment)
        {
            ecmApiHelper.UpdateEcmBuildMilestone(ecmMasterRecordId, milestone, comment);
        }

        /// <summary>
        /// Get a Build Record by Build Record Id
        /// </summary>
        /// <param name="buildRecordId">The Id of the record</param>
        /// <returns>The Build Record that matches the build record Id</returns>
        public BuildRecord GetBuildRecordByBuildRecordId(int buildRecordId)
        {
            return buildRepository.GetBuildRecordByBuildRecordId(buildRecordId);
        }

        /// <summary>
        /// Create a new build milestone record
        /// </summary>
        /// <param name="milestone">The new build milestone record to be created</param>
        /// <param name="updatedBy">The User Id of the user updating the record</param>
        public int CreateBuildMilestone(BuildMilestonesRecord milestone, int updatedBy)
        {
            return buildRepository.CreateBuildMilestone(milestone, updatedBy);
        }

        /// <summary>
        /// Get the total number of Code Coverage scans run for a given build record
        /// </summary>
        /// <param name="buildRecordId">The id of the build</param>
        /// <returns>Total number of Code Coverage scans for the build. Return null if an error occurs</returns>
        private int? GetTotalCodeCoverageScansRunByBuildRecordId(int buildRecordId)
        {
            return codeCoverageRepository.GetCodeCoverageResults(buildRecordId).Count();
        }

        /// <summary>
        /// Get the total number of Protex scans run for a given build record
        /// </summary>
        /// <param name="buildRecordId">The id of the build</param>
        /// <returns>Total number of Protex scans for the build. Return null if an error occurs</returns>
        private int GetTotalProtexScansRunByBuildRecordId(int buildRecordId)
        {
            // Get the total number of Protex scans run for the build id
            return protexRepository.GetProtexResultsCount(buildRecordId);
        }

        /// <summary>
        /// Returns the build information as a string
        /// Used for logging
        /// </summary>
        /// <param name="Build">The object containing the data to return as a string</param>
        /// <returns>The build information as a string</returns>
        public string GenerateBuildInfoAsString(BuildRecordModel Build)
        {
            return backendHelper.GenerateBuildInfoAsString(Build);
        }

        /// <summary>
        /// Update build record with result
        /// </summary>
        /// <param name="buildRecordId">The id of the record to be updated</param>
        /// <param name="buildResult">The result for the build record</param>
        /// <param name="updatedBy">The User ID of the User updating the Record</param>
        public void UpdateBuildWithResult(int buildRecordId, string buildResult, int updatedBy)
        {
            buildRepository.UpdateBuildWithResult(buildRecordId, buildResult, updatedBy);
        }

        /// <summary>
        /// Get the number of VerDir failures for the given build record ID
        /// </summary>
        /// <param name="buildRecordId">The build record id to search under</param>
        /// <returns>The number of VerDir failures for the given build record ID</returns>
        private int? GetVerDirFailures(int buildRecordId)
        {
            return verDirRepository.GetFailureCount(buildRecordId);
        }

        /// <summary>
        /// Get the number of QwietAI scans for the given build record ID
        /// </summary>
        /// <param name="buildRecordId">The build record id to search under</param>
        /// <returns>The number of QwietAI scans for the given build record ID</returns>
        private int? GetQwietAiScans(int buildRecordId)
        {
            return qwietAiRepository.GetScanCount(buildRecordId);
        }

        /// <summary>
        /// Get the number of Coverity failures for the given build record ID
        /// </summary>
        /// <param name="buildRecordId">The build record id to search under</param>
        /// <returns>The number of Coverity failures for the given build record ID</returns>
        private int? GetCoverityFailures(int buildRecordId)
        {
            return coverityRepository.GetFailureCount(buildRecordId);
        }

        /// <summary>
        /// Based on the test records for the build record ID passed, enumerate an overall test result
        /// </summary>
        /// <param name="buildRecordId">The build record id to search under</param>
        /// <returns>An overall test result</returns>
        private string GetOverallTestResult(int buildRecordId) => testRepository.GetOverallTestResult(buildRecordId);

        /// <summary>
        /// Gets all active build milestones
        /// </summary>
        /// <param name="minPromotionState">(Optional) The minimum promotion state of the milestones</param>
        /// <returns>A list of all active build milestones</returns>
        public IEnumerable<BuildMilestoneDto> GetActiveBuildMilestones(int? minPromotionState)
        {
            return buildRepository.GetActiveBuildMilestones(minPromotionState).Select(BuildMilestoneDto.Create);
        }

        /// <summary>
        /// Gets the build milestone history
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A list of all build milestones related to the build record id</returns>
        public IEnumerable<BuildMilestoneRecordDto> GetBuildMilestoneHistory(int buildRecordId)
        {
            return buildRepository
                .GetBuildMilestoneHistory(buildRecordId)
                .GroupBy(
                    record => BuildMilestoneRecordDto.Create(record),
                    (record, group) =>
                    {
                        record.Actions = group.Where(g => g.Action != null).Select(BuildMilestoneActionDto.Create);
                        return record;
                    }
                );
        }

        /// <summary>
        /// Gets the build milestone progression
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A list of build milestones</returns>
        public IEnumerable<BuildMilestoneDto> GetBuildMilestoneProgression(int buildRecordId)
        {
            // Get the milestone the build record is at currently
            var buildRecord = buildRepository.GetBuildRecordByBuildRecordId(buildRecordId);
            var currentMilestoneId = buildRecord.BuildMilestone;
            var currentBuildMilestone = buildRepository.GetBuildMilestoneById(currentMilestoneId);

            // Return all active milestones that are above the current milestone
            return buildRepository
                .GetAllowedBuildMilestoneProgressions(m =>
                    (
                        m.BuildMilestone.BuildMilestoneLevel >= currentBuildMilestone.BuildMilestoneLevel
                        || currentBuildMilestone.CanRepeatMilestoneLevel == m.BuildMilestone.BuildMilestoneLevel
                    )
                    && m.BuildMilestone.Active == 1
                )
                .GroupBy(
                    b => BuildMilestoneDto.Create(b.BuildMilestone),
                    (b, group) =>
                    {
                        b.Actions = group
                            .Where(a => a.MilestoneActionConfig != null)
                            .GroupBy(a => BuildMilestoneActionConfigDto.Create(a.MilestoneActionConfig), (a, _) => a);
                        return b;
                    }
                );
        }

        /// <summary>
        /// Gets a build record
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A build record</returns>
        public BuildRecordDto GetBuildRecord(int buildRecordId)
        {
            var build = buildRepository.GetBuildRecord(buildRecordId);
            if (build == null)
            {
                throw new BuildNotFoundException(buildRecordId);
            }
            var serverProvisioningTime = provisioningRepository.GetServerCreationTime(build.Record.BuildRecordId);
            return BuildRecordDto.Create(build, radarConfiguration, serverProvisioningTime);
        }

        /// <summary>
        /// Gets a build record by component and build number
        /// </summary>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <param name="buildNumber">The build number</param>
        /// <param name="packageNumber">The package number (Optional)</param>
        /// <param name="type">The job type</param>
        /// <returns>A build record</returns>
        public BuildRecordDto GetBuildRecord(
            string componentName,
            string componentVersion,
            int? buildNumber,
            int? packageNumber,
            string type
        )
        {
            var component = componentRepository.getComponentByNameAndVersion(componentName, componentVersion);
            if (component == null)
            {
                throw new NotFoundException("Could not find the specified component and version.");
            }
            if (buildNumber == null)
            {
                throw new BadRequestException("Build number is not specified.");
            }
            var jobTypes = GetJobTypeByBuildType(type);
            var build = buildRepository.GetBuildRecord(component.ComponentId, buildNumber, packageNumber, jobTypes);
            if (build == null)
            {
                throw new NotFoundException("build", buildNumber.Value.ToString(), "number");
            }
            var serverProvisioningTime = provisioningRepository.GetServerCreationTime(build.Record.BuildRecordId);
            return BuildRecordDto.Create(build, radarConfiguration, serverProvisioningTime);
        }

        /// <summary>
        /// Get the next build number
        /// </summary>
        /// <param name="componentId">The componentId</param>
        /// <returns>The next build number</returns>
        public int GetNextBuildNumber(int componentId)
        {
            return buildRepository.GetNextBuildNumber(componentId);
        }

        /// <summary>
        /// Create build message records in the database
        /// </summary>
        /// <param name="model">The build logs</param>
        /// <returns>True if the records are created, false otherwise</returns>
        public void CreateBuildLog(BuildLogModel model)
        {
            buildRepository.CreateBuildLog(model);
        }

        public BugTrackingInfoDto GetBugTrackingBuildInfo(int buildRecordId)
        {
            var record = buildRepository.GetBuildRecordByBuildRecordId(buildRecordId);
            if (record == null)
            {
                throw new BuildNotFoundException(buildRecordId);
            }
            return BugTrackingInfoDto.Create(record);
        }

        /// <summary>
        /// Get recent builds by component
        /// </summary>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <param name="type">The job type</param>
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
        public IEnumerable<BuildRecordWithComponentAndMilestoneDto> GetBuildRecords(
            string componentName,
            string componentVersion,
            string type,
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
            if (limit.HasValue && limit < 1)
            {
                throw new BadRequestException("Limit must be a positive number");
            }
            if (milestoneHistory && milestoneId == 0)
            {
                throw new BadRequestException("Milestone ID is needed for milestone history");
            }
            var jobTypes = GetJobTypeByBuildType(type);
            if (jobTypes.Count == 0)
            {
                throw new BadRequestException($"Invalid job type '{type}'.");
            }
            var records = buildRepository.GetBuildRecords(
                componentName,
                componentVersion,
                jobTypes,
                branch,
                buildNumber,
                packageNumber,
                onlyMaxPackage,
                milestoneId,
                milestoneHistory,
                promotionState,
                exactPromotionState,
                limit
            );
            return records.Select(BuildRecordWithComponentAndMilestoneDto.Create);
        }

        /// <summary>
        /// Get builds by component
        /// </summary>
        /// <param name="promotionState">The build promotion state</param>
        /// <param name="minutes">The minutes ago that a build was promoted</param>
        /// <param name="type">The job type</param>
        /// <returns>A list of build records</returns>
        public IEnumerable<BuildRecordWithComponentAndMilestoneDto> GetLatestPromotedBuilds(int promotionState, int minutes, string type)
        {
            if (!IsBuildTypeValid(type))
            {
                throw new BadRequestException($"Type '{type}' is not recognized.");
            }
            var jobTypes = GetJobTypeByBuildType(type);
            var records = buildRepository.GetLatestPromotedBuilds(promotionState, minutes, jobTypes);
            return records.Select(BuildRecordWithComponentAndMilestoneDto.Create);
        }

        /// <summary>
        /// Get most recent build milestones
        /// </summary>
        /// <param name="minutes">The minutes ago that a build was promoted</param>
        /// <param name="type">The job type</param>
        /// <returns>A list of build records</returns>
        public IEnumerable<BuildRecordWithComponentAndMilestoneDto> GetLatestBuildMilestones(int minutes, string type)
        {
            if (!IsBuildTypeValid(type))
            {
                throw new BadRequestException($"Type '{type}' is not recognized.");
            }
            var jobTypes = GetJobTypeByBuildType(type);
            return buildRepository.GetLatestBuildMilestones(minutes, jobTypes).Select(BuildRecordWithComponentAndMilestoneDto.Create);
            ;
        }

        /// <summary>
        /// Get appropriate build milestones
        /// </summary>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <returns>A list of build milestone records</returns>
        public IEnumerable<BuildMilestoneDto> GetBuildMilestones(string componentName, string componentVersion)
        {
            if (componentVersion == null || componentVersion.ToUpper().Contains("NULL"))
            {
                var componentList = componentRepository.GetComponentsByName(componentName);
                if (!componentList.Any())
                {
                    throw new NotFoundException("component", componentName);
                }
                return buildRepository.GetBuildMilestones().Select(BuildMilestoneDto.Create);
            }
            else
            {
                var component = componentRepository.getComponentByNameAndVersion(componentName, componentVersion);
                if (component == null)
                {
                    throw new NotFoundException("component", componentName + " " + componentVersion);
                }
                return buildRepository.GetBuildMilestones(component.ComponentId).Select(BuildMilestoneDto.Create);
            }
        }

        /// <summary>
        /// Check if we have seen results for this build before
        /// </summary>
        /// <param name="model">The build data to check against</param>
        /// <returns>An error message, empty if success</returns>
        public string DoesBuildRecordExistForPackaging(BuildRecordModel model)
        {
            // Check if we have a row in the build records table that mathches this productid, componentid and build number
            var productId = productRepository.GetProductId(model.Product);
            var componentId = componentRepository.GetComponentId(model.Product, model.Component, model.ComponentVersion);
            var buildRecord = buildRepository.GetBuildRecordByTaxonomyAndBuildNumber(productId, componentId, model.PackageToBuildNumber);
            if (buildRecord == null)
            {
                return $"The build with number '{model.PackageToBuildNumber}' was not found.";
            }
            if (buildRecord.Type == "Default")
            {
                return "Cannot create a package for type 'Default'.";
            }
            return string.Empty;
        }

        /// <summary>
        /// Used by Orbit to search for particular builds
        /// </summary>
        /// <returns>The build record</returns>
        public BuildRecordDto SearchBuildRecord(
            string productName,
            string componentName,
            string componentVersion,
            string milestone,
            int? buildNumber,
            string type,
            string packageType,
            int? packageNumber,
            bool useExactMilestone
        )
        {
            // Get all the build records for the given details
            var productId = productRepository.GetProductId(productName);
            var componentId = componentRepository.GetComponentId(productName, componentName, componentVersion);

            //Find the build milestone
            var bm = buildRepository.GetBuildMilestoneByName(milestone);
            if (bm == null)
            {
                throw new NotFoundException("milestone", milestone);
            }

            var types = GetJobTypeByBuildType(type);
            var br = buildRepository.SearchBuildRecord(
                productId,
                componentId,
                buildNumber,
                type,
                packageType,
                packageNumber,
                useExactMilestone,
                bm,
                types
            );
            if (br == null)
            {
                throw new NotFoundException();
            }
            var serverProvisioningTime = provisioningRepository.GetServerCreationTime(br.Record.BuildRecordId);
            return BuildRecordDto.Create(br, radarConfiguration, serverProvisioningTime);
        }

        /// <summary>
        /// Finds the highest build number at a build milestone
        /// </summary>
        /// <param name="data">The build information</param>
        /// <returns>The build number, null if not found</returns>
        public int? GetBuildNumberByLatestBuildMilestone(BuildRecordModel data)
        {
            var productId = productRepository.GetProductId(data.Product);
            var componentId = componentRepository.GetComponentId(data.Product, data.Component, data.ComponentVersion);
            var bm = buildRepository.GetBuildMilestoneByName(data.PackageToLatestBuildMilestone);
            if (bm == null)
            {
                return null;
            }
            var record = buildRepository.GetLatestBuildRecordByMilestone(productId, componentId, bm);
            //Return null if nothing found else the build number
            return record == null ? null : record.BuildNumber;
        }

        /// <summary>
        /// Generates the next pacakge number
        /// </summary>
        /// <param name="componentId">The component id</param>
        /// <param name="buildNumber">The buildNumber</param>
        /// <returns>The package number, null if not successful</returns>
        public int? GeneratePackageNumber(int componentId, int buildNumber, string type)
        {
            if (type == "Package" || type == "BuildAndPackage")
            {
                //If type is package then need to generate a package number
                var latestPackage = buildRepository.GetLatestPackageByComponentAndBuildNumber(componentId, buildNumber);
                if (latestPackage == null)
                {
                    return 1;
                }
                else
                {
                    return latestPackage.PackageNumber + 1;
                }
            }
            else
            {
                return null;
            }
        }

        /// <summary>
        /// Check if the build type is valid
        /// </summary>
        /// <param name="value">The build type</param>
        /// <returns>True if valid, else falise</returns>
        public bool IsBuildTypeValid(string value)
        {
            var ValidBuildTypeValuesDomain = int.Parse(radarConfiguration.ValidBuildTypeValuesDomain);
            return systemRepository.DoesEnumerateExistByDomainAndText(ValidBuildTypeValuesDomain, value);
        }

        /// <summary>
        /// Get the job type by the build type
        /// </summary>
        /// <param name="type">The build type - build/package</param>
        /// <returns>List of job types</returns>
        public List<string> GetJobTypeByBuildType(string type)
        {
            var result = new List<string>();
            var validBuildTypeValuesDomain = int.Parse(radarConfiguration.ValidBuildTypeValuesDomain);
            var domainForJobTypeList = systemRepository.GetEnumerateExistByDomainAndText(validBuildTypeValuesDomain, type);
            if (domainForJobTypeList != null)
            {
                result = systemRepository.GetEnumeratesByDomain(int.Parse(domainForJobTypeList.Key)).Select(e => e.Key).ToList();
            }
            return result;
        }

        /// <summary>
        /// Get builds by component name for all versions
        /// </summary>
        /// <param name="componentName">The component name</param>
        /// <param name="type">The job type. Defaults to Build</param>
        /// <param name="promotionState">The minimum promotion state of the builds</param>
        /// <returns>A list of build records</returns>
        public IEnumerable<string> GetBuildNumbersWithVersionForComponent(string componentName, string type, int promotionState)
        {
            var components = componentRepository.GetComponentsByName(componentName).Select(c => c.Component);
            if (components == null || components.Count() < 1)
            {
                throw new NotFoundException("component", componentName);
            }
            if (!IsBuildTypeValid(type))
            {
                throw new BadRequestException($"Type '{type}' is not recognized.");
            }
            var jobTypes = GetJobTypeByBuildType(type);
            var builds = buildRepository.GetBuildRecordWithComponentAndMilestoneInfos(components, jobTypes, promotionState);
            return builds
                .OrderBy(b => b.ComponentVersion)
                .ThenByDescending(b => b.BuildRecordId)
                .Select(b => b.ComponentVersion + "." + b.BuildNumber + (b.PackageNumber == null ? "" : "." + b.PackageNumber))
                .ToList();
        }

        /// <summary>
        /// Get builds by component name for all versions
        /// </summary>
        /// <param name="componentName">The component name</param>
        /// <param name="type">The job type. Defaults to Build</param>
        /// <param name="promotionState">The minimum promotion state of the builds</param>
        /// <returns>A list of build records</returns>
        public IEnumerable<BuildIdAndVersionDto> GetBuildsWithIDsForComponents(string componentName, string type, int promotionState)
        {
            var components = componentRepository.GetComponentsByName(componentName).Select(c => c.Component);
            if (components == null || components.Count() < 1)
            {
                throw new NotFoundException("component", componentName);
            }
            if (!IsBuildTypeValid(type))
            {
                throw new BadRequestException($"Type '{type}' is not recognized.");
            }
            var jobTypes = GetJobTypeByBuildType(type);
            return buildRepository
                .GetBuildRecordWithComponentAndMilestoneInfos(components, jobTypes, promotionState)
                .OrderBy(b => b.ComponentVersion)
                .ThenByDescending(b => b.BuildRecordId)
                .Select(b => BuildIdAndVersionDto.Create(b.BuildRecordId, b.ComponentVersion));
        }

        /// <summary>
        /// Move builds to a new product
        /// </summary>
        /// <param name="componentId">The component id</param>
        /// <param name="productId">The product id</param>
        public void MoveBuildsToNewProductByComponentId(int componentId, int productId)
        {
            buildRepository.MoveBuildsToNewProductByComponentId(componentId, productId);
        }

        /// <summary>
        /// Based on the InterOp test records for the build record ID passed, enumerate an overall InterOp test result
        /// </summary>
        /// <param name="buildRecordId">The build record id to search under</param>
        /// <returns>An overall test result</returns>
        private string GetOverallInterOpTestResult(int buildRecordId)
        {
            var testRecords = interOpRepository.GetInterOpTestRecordByBuildRecordId(buildRecordId);
            if (!testRecords.Any())
            {
                return string.Empty;
            }
            else if (testRecords.Where(t => t.Result.ToLower() == "failed").Any())
            {
                return "FAILED";
            }
            else if (testRecords.Where(t => t.Result.ToLower() == "pending").Any())
            {
                return "PENDING";
            }
            else if (testRecords.Where(t => t.Result.ToLower() == "passed").Any())
            {
                return "PASSED";
            }
            return string.Empty;
        }

        /// <summary>
        /// Update Whitelisting Status
        /// </summary>
        /// <param name="buildRecordId">The Build record to be updated</param>
        /// <param name="status">The whitelisting status id</param>
        /// <param name="updatedBy">The User ID of the User updating the Record</param>
        public void UpdateWhitelistingStatus(int buildRecordId, int status, int updatedBy)
        {
            buildRepository.UpdateWhitelistingStatus(buildRecordId, status, updatedBy);
        }

        /// <summary>
        /// Get whitelisting status by name
        /// </summary>
        /// <param name="name">The whitelisting status name</param>
        /// <returns>Whitelisting status</returns>
        public WhitelistingStatus GetWhitelistingStatusByName(string name)
        {
            return buildRepository.GetWhitelistingStatusByName(name);
        }

        /// <summary>
        /// Get whitelisting status for a build
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>Whitelisting status</returns>
        public WhitelistingStatus GetWhitelistingStatus(int buildRecordId)
        {
            return buildRepository.GetWhitelistingStatus(buildRecordId);
        }

        /// <summary>
        /// Set RetainPermanently Flag by BuildRecordID
        /// </summary>
        /// <param name="buildRecordId">The Build record to be updated</param>
        /// <param name="isDependency">Whether this is a dependency or a main build record</param>
        /// <returns>A list of actions</returns>
        public IEnumerable<FlatBuildMilestoneAction> SetRetainPermanentlyFlag(int buildRecordId, bool isDependency)
        {
            var responses = new List<FlatBuildMilestoneAction>();
            //Check if the build has orbit dependencies
            var orbitDependencies = bomRepository.GetOrbitDependenciesByBuildId(buildRecordId, true, 0);
            //Mark each dependency as permanently retained
            foreach (var dependency in orbitDependencies)
            {
                if (dependency.DependencyBuildRecord.RetainPermanently != 1)
                {
                    responses.AddRange(SetRetainPermanentlyFlag(dependency.DependencyBuildRecord.BuildRecordId, true));
                    if (responses.Any(r => r.Action.Type == "Error"))
                    {
                        return responses;
                    }
                }
            }
            //Mark the main build record as permanently retained
            responses.Add(buildRepository.SetRetainPermanentlyFlag(buildRecordId, isDependency));
            return responses;
        }

        /// <summary>
        /// Create new build node
        /// </summary>
        /// <param name="node">The Build node to create</param>
        /// <param name="userId">The user id</param>
        /// <returns>The id of the build node</returns>
        public int CreateBuildNode(NodeModel node, int userId)
        {
            return buildRepository.CreateBuildNode(node, userId);
        }

        /// <summary>
        /// Get build node by id
        /// </summary>
        /// <param name="nodeId">The Build node id</param>
        /// <returns>Build node</returns>
        public BuildNode GetBuildNodeById(int nodeId)
        {
            return buildRepository.GetBuildNodeById(nodeId);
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
            buildRepository.UpdateAvScanStatus(buildRecordId, status, promotionState, error);
        }

        /// <summary>
        /// Update av dat version
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="version">The av dat version</param>
        public void UpdateAvDatVersion(int buildRecordId, string version)
        {
            buildRepository.UpdateAvDatVersion(buildRecordId, version);
        }

        /// <summary>
        /// Gets a list of build parameters.
        /// </summary>
        /// <param name="buildRecordId">The Build record id</param>
        public IEnumerable<BuildParameterDto> GetBuildParameters(int buildRecordId)
        {
            return buildRepository.GetBuildParameters(buildRecordId).Select(BuildParameterDto.Create);
        }

        /// <summary>
        /// Returns a filtered, sorted and paginated list of builds by component config id
        /// </summary>
        /// <param name="componentConfigId">Thecomponent config id</param>
        /// <param name="request">The information necessary to filter, sort and paginate the list of builds</param>
        /// <returns>List of BuildRecords</returns>
        public BuildsForComponentDto GetBuildsForComponent(int componentConfigId, GetBuildsByComponentModel request)
        {
            var query = buildRepository.GetBuildsForComponent(componentConfigId, request);
            return new BuildsForComponentDto
            {
                Builds = tableTools.Process(query, request),
                Count = tableTools.Count(query, request),
                Columns = tableTools.Columns(),
            };
        }

        /// <summary>
        /// Returns a filtered, sorted and paginated list of builds by component id
        /// </summary>
        /// <param name="componentId">The component id</param>
        /// <param name="request">The information necessary to filter, sort and paginate the list of builds</param>
        /// <returns>List of BuildRecords</returns>
        public BuildsForComponentDto GetBuildsForComponentVersion(int componentId, GetBuildsByVersionModel request)
        {
            var query = buildRepository.GetBuildsForComponentVersion(componentId, request);
            return new BuildsForComponentDto
            {
                Builds = tableTools.Process(query, request),
                Count = tableTools.Count(query, request),
                Columns = tableTools.Columns(),
            };
        }

        /// <summary>
        /// Get a Build Record by Guid
        /// </summary>
        /// <param name="guid">The Guid of the record</param>
        /// <returns>The Build Record that matches the Guid</returns>
        public BuildRecordDto GetBuildByGuid(string guid)
        {
            var build = buildRepository.GetBuildByGuid(guid);
            if (build == null)
            {
                throw new NotFoundException("build", guid, "guid");
            }
            var serverProvisioningTime = provisioningRepository.GetServerCreationTime(build.Record.BuildRecordId);
            return BuildRecordDto.Create(build, radarConfiguration, serverProvisioningTime);
        }

        /// <summary>
        /// Add the responses of the actions executed as part of a milestone change
        /// </summary>
        /// <param name="recordId">The id of the build milestone record to update</param>
        /// <param name="responses">The action responses to add</param>
        public void AddActionsToBuildMilestone(int recordId, IEnumerable<BuildMilestonesAction> responses)
        {
            buildRepository.AddActionsToBuildMilestone(recordId, responses);
        }

        /// <summary>
        /// Marks a set of build records as cleaned up
        /// </summary>
        /// <param name="buildRecordIds">The IDs of the build records to set as cleaned up</param>
        /// /// <param name="updatedBy">The ID of the user performing the Cleanup</param>
        public void CleanUp(int[] buildRecordIds, int updatedBy)
        {
            buildRepository.CleanUp(buildRecordIds, updatedBy);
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
            return buildRepository.GetBuildRecord(productId, componentId, buildNumber, packageNumber);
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
            return buildRepository.SaveBuildData(buildRecord, bom, bmHistory, buildArtifactArtifactory, buildArtifactFileshare);
        }

        /// <summary>
        /// Converts Build Milestone models to records
        /// </summary>
        /// <param name="models">The list of build milestone models</param>
        /// <returns>A list of build milestones records</returns>
        public IEnumerable<BuildMilestonesRecord> GetBuildMilestonesHistoryFromModel(IEnumerable<BuildMilestoneModel> models)
        {
            var records = new List<BuildMilestonesRecord>();
            if (models == null || models.Count() < 1)
            {
                return records;
            }
            int previousMilestoneId = 1;
            foreach (var model in models.OrderBy(m => m.Timestamp))
            {
                var milestoneId = GetBuildMilestoneId(model.BuildMilestone);
                if (previousMilestoneId != milestoneId)
                {
                    records.Add(
                        new BuildMilestonesRecord
                        {
                            PreviousBuildMilestoneId = previousMilestoneId,
                            NewBuildMilestoneId = milestoneId,
                            Comment = model.Comment,
                            CreatedOn = model.Timestamp,
                            Timestamp = backendHelper.GetTimestamp(model.Timestamp),
                            Username = model.Username,
                        }
                    );
                }
                previousMilestoneId = milestoneId;
            }

            return records;
        }

        /// <summary>
        /// Sets the S3Copied flag on a given BuildRecordID to true
        /// </summary>
        /// <param name="buildRecordId">The buildRecordId to update</param>
        /// <param name="updatedBy">The User ID updating the build Record</param>
        public void SetS3Copied(int buildRecordId, int updatedBy)
        {
            buildRepository.SetS3Copied(buildRecordId, updatedBy);
        }

        /// <summary>
        /// Whether the AV scan for a build is successful
        /// </summary>
        /// <param name="buildRecordId">The build record id to check</param>
        /// <returns>True if the AV scan is successful</returns>
        public bool IsAvScanSuccessful(int buildRecordId) => buildRepository.IsAvScanSuccessful(buildRecordId);

        /// <summary>
        /// Sets the AvScan job id on a given BuildRecordID
        /// </summary>
        /// <param name="buildRecordId">The buildRecordId to update</param>
        /// <param name="jobId">The AvScan job id</param>
        public void SetAvScanJobId(int buildRecordId, string jobId)
        {
            buildRepository.SetAvScanJobId(buildRecordId, jobId);
        }

        /// <summary>
        /// Gets a list of configured milestone actions on a promotion state
        /// </summary>
        /// <param name="promotionState">The promotion state</param>
        /// <returns>List of milestone actions</returns>
        public IEnumerable<MilestoneActionConfig> GetMilestoneActionConfigs(int promotionState)
        {
            return buildRepository.GetMilestoneActionConfigs(promotionState);
        }

        /// <summary>
        /// Get a build logs for a build record
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>List of build logs</returns>
        public IEnumerable<BuildLogDto> GetBuildLogs(int buildRecordId)
        {
            return buildRepository.GetBuildLogs(buildRecordId).Select(BuildLogDto.Create);
        }

        ///<summary>
        /// Get a build logs for a build record
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="comment">The build comment</param>
        public void SetComment(int buildRecordId, string comment)
        {
            if (buildRepository.GetBuildRecordByBuildRecordId(buildRecordId) == null)
            {
                throw new BuildNotFoundException(buildRecordId);
            }
            buildRepository.SetComment(buildRecordId, comment);
        }

        public IEnumerable<BuildRecord> CancelAllBuildsForProduct(Product p) => buildRepository.CancelAllBuildsForProduct(p);
    }
}
