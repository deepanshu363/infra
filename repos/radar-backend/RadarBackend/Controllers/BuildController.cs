using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Actions;
using RadarBackend.Attributes;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Helpers;
using RadarBackend.Libraries;
using RadarBackend.Mappers;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Local.Mapper;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Local.Validation;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.Taxonomy;
using RadarBackend.Security;
using RadarBackend.Services;
using RadarBackend.Validators;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Build controller
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class BuildController(
        IActionFactory actionFactory,
        IArtifactoryInstanceService artifactoryInstanceService,
        IAvScanService avScanService,
        IBackendHelper backendHelper,
        IBuildService buildService,
        IClaimHandler claimHandler,
        IComponentService componentService,
        IRadarConfiguration radarConfiguration,
        ILogger<BuildController> logger,
        IJenkinsService jenkinsService,
        IMapperFactory mapperFactory,
        IProductService productService,
        IProvisioningService provisioningService,
        ISystemService systemService,
        ITaxonomyConfiguration taxonomyConfiguration,
        IValidatorFactory validatorFactory,
        TimeProvider timeProvider
    ) : BaseController
    {
        private static readonly object syncLock = new object();

        /// <summary>
        /// Update the link to build artifacts for a build.
        /// </summary>
        /// <param name="model">Build artifact model.</param>
        [HttpPost("ArtifactoryUrl")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Artifactory instance not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        public void ArtifactoryUrl([Required] ArtifactoryUrlModel model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordID);
            var instance = artifactoryInstanceService.GetArtifactoryInstanceByName(model.ArtifactoryInstanceName);
            if (instance == null)
            {
                throw new NotFoundException("artifactory instance", model.ArtifactoryInstanceName);
            }
            buildService.SetArtifactoryUrl(model, instance.Id, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Gets a build record by id, or component and build number.
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <param name="buildNumber">The build number</param>
        /// <param name="packageNumber">The Package Number (Optional)</param>
        /// <param name="type">The job type. Defaults to Build</param>
        /// <returns>The matched build record.</returns>
        [HttpGet("BuildRecord")]
        [ProducesResponseType(typeof(BuildRecordDto), 200)]
        [SwaggerResponse(400, "Invalid build number.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        public BuildRecordDto BuildRecord(
            int? buildRecordId = null,
            string componentName = null,
            string componentVersion = null,
            int? buildNumber = null,
            int? packageNumber = null,
            string type = "Build"
        )
        {
            if (buildRecordId.HasValue)
            {
                return buildService.GetBuildRecord(buildRecordId.Value);
            }
            return buildService.GetBuildRecord(componentName, componentVersion, buildNumber, packageNumber, type);
        }

        /// <summary>
        /// Create a build record.
        /// </summary>
        /// <param name="model">The build record to create.</param>
        /// <returns>The build number, package number and build record id.</returns>
        [HttpPost("BuildRecord")]
        [ValidateModelFilter]
        [DuplicateFilter("guid")]
        [ProducesResponseType(typeof(BuildNumberDto<string>), 200)]
        [SwaggerResponse(400, "Invalid type.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Milestone not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.ProductNameInModel, "Product")]
        public BuildNumberDto<string> BuildRecord([Required] BuildRecordModel model)
        {
            if (string.IsNullOrEmpty(model.KickOffComment))
            {
                model.KickOffComment = " ";
            }

            //Set build number to a meaningful value so we minimize the locked code section
            bool generateBuildNumber;
            bool generatePackageNumber;
            //if type is not passed in then use default value
            if (string.IsNullOrWhiteSpace(model.Type) || model.Type.ToLower().Equals("default"))
            {
                model.Type = "Default";
                model.PackageNumber = null;
                generatePackageNumber = false;
                generateBuildNumber = true;
            }
            else if (model.Type.ToLower().Equals("build"))
            {
                model.Type = "Build";
                model.PackageNumber = null;
                generatePackageNumber = false;
                generateBuildNumber = true;
            }
            else if (model.Type.ToLower().Equals("buildandpackage"))
            {
                model.Type = "BuildAndPackage";
                generatePackageNumber = true;
                generateBuildNumber = true;
            }
            else if (model.Type.ToLower().Equals("package"))
            {
                model.Type = "Package";
                generatePackageNumber = true;
                generateBuildNumber = false;
            }
            else
            {
                throw new BadRequestException($"Unrecognized type '{model.Type}'.");
            }

            if (model.Type.Equals("Package"))
            {
                //Check if the package is for a specific build number and if it exists
                if (model.PackageToBuildNumber != null)
                {
                    var error = buildService.DoesBuildRecordExistForPackaging(model);
                    if (!string.IsNullOrEmpty(error))
                    {
                        throw new BadRequestException(error);
                    }
                    model.BuildNumber = model.PackageToBuildNumber;
                }
                else //Else the packaging will be done to the latest build milestone
                {
                    if (string.IsNullOrEmpty(model.PackageToLatestBuildMilestone))
                    {
                        model.PackageToLatestBuildMilestone = "BUILD PASSED";
                    }

                    model.PackageToBuildNumber = buildService.GetBuildNumberByLatestBuildMilestone(model);

                    if (model.PackageToBuildNumber == null)
                    {
                        throw new NotFoundException($"Could not find a build for milestone '{model.PackageToLatestBuildMilestone}'.");
                    }

                    model.BuildNumber = model.PackageToBuildNumber;
                }
            }

            if (new List<string> { "Package", "BuildAndPackage" }.Contains(model.Type))
            {
                if (string.IsNullOrEmpty(model.PackageType))
                {
                    model.PackageType = "N/A";
                }
            }
            else
            {
                model.PackageType = string.Empty;
            }

            int newBuildRecordId;
            lock (syncLock)
            {
                model.CreatedBy = claimHandler.GetLoggedInUserId();
                model.UpdatedBy = model.CreatedBy;
                // Data is valid - commit results to database
                newBuildRecordId = buildService.AddNewBuildRecord(model, generateBuildNumber, generatePackageNumber);
            }

            var build = buildService.GetBuildRecordByBuildRecordId(newBuildRecordId);
            return new BuildNumberDto<string>
            {
                BuildNumber = build.BuildNumber.ToString(),
                BuildRecordID = newBuildRecordId.ToString(),
                PackageNumber = build.PackageNumber == null ? "" : build.PackageNumber.ToString(),
            };
        }

        /// <summary>
        /// Add or update a build step for a build.
        /// </summary>
        /// <param name="model">The build step model.</param>
        [HttpPost("BuildStep")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        public void BuildStep([Required] BuildStepModel model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordID);
            buildService.UpdateBuildStep(model);
        }

        /// <summary>
        /// Get the list of active build milestones.
        /// </summary>
        /// <param name="minPromotionState">Optional minimum promotion state.</param>
        /// <returns>The list of milestones.</returns>
        [HttpGet("BuildMilestone")]
        public IEnumerable<BuildMilestoneDto> BuildMilestone(int? minPromotionState = null)
        {
            return buildService.GetActiveBuildMilestones(minPromotionState);
        }

        /// <summary>
        /// Update a build to the specified milestone.
        /// </summary>
        /// <param name="model">The build milestone model.</param>
        /// <returns>The build milestone history.</returns>
        [HttpPost("BuildMilestone")]
        [ValidateModelFilter]
        [ProducesResponseType(typeof(IEnumerable<BuildMilestoneRecordDto>), 200)]
        [SwaggerResponse(400, "Validation failed.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        public IEnumerable<BuildMilestoneRecordDto> BuildMilestone([Required] BuildMilestoneData model)
        {
            var record = buildService.GetBuildRecordByBuildRecordId(model.BuildRecordID);
            if (record == null)
            {
                throw new BuildNotFoundException(model.BuildRecordID);
            }
            int currentBuildMilestoneId = record.BuildMilestone;
            // Check that we have a valid BuildMilestone passed
            int newBuildMileStoneId = buildService.GetBuildMilestoneId(model.BuildMilestone);

            //Run validators
            var nextPromotionState = buildService.GetBuildMilestonePromotionState(newBuildMileStoneId);
            var validatorModel = new ValidatorModel
            {
                BuildRecord = record,
                CurrentBuildMilestoneId = record.BuildMilestone,
                NewBuildMilestoneId = newBuildMileStoneId,
            };

            var bom = record.Boms.SingleOrDefault();
            var validations = radarConfiguration.MileStoneChangeValidation.Split(':');

            foreach (var validationConfig in validations)
            {
                validations = validationConfig.Split(',');
                var validationMilestone = int.Parse(validations[0]);
                var validationClassName = validations[1];
                var buildSystems = validations[2].Split('~').ToList();
                if (bom != null && buildSystems.Contains(bom.BuildSystem.ToLower()))
                {
                    if (nextPromotionState >= validationMilestone)
                    {
                        var validator = validatorFactory.CreateValidator(validationClassName);
                        logger.LogInformation($"Started validation {validationClassName}.");
                        var response = validator.Validate(validatorModel);
                        if (!string.IsNullOrEmpty(response))
                        {
                            logger.LogInformation($"Validation failed {validationClassName}: {response}.");
                            throw new BadRequestException(response);
                        }
                        logger.LogInformation($"Validation successful {validationClassName}.");
                    }
                }
            }

            // Update the table that tracks the build record history through the milestones also
            var createdOn = timeProvider.GetUtcNow().UtcDateTime;
            var bmRecord = new BuildMilestonesRecord
            {
                BuildRecordId = model.BuildRecordID,
                PreviousBuildMilestoneId = currentBuildMilestoneId,
                NewBuildMilestoneId = newBuildMileStoneId,
                Username = claimHandler.GetLoggedInUsername(),
                Comment = model.Comment,
                Timestamp = backendHelper.GetTimestamp(createdOn),
                CreatedOn = createdOn,
            };
            var id = buildService.CreateBuildMilestone(bmRecord, claimHandler.GetLoggedInUserId());

            // Update the mocked record for this build in ECM also

            // Get the master record IDs (eCM primary key) of the mocked records in eCM (stored in the CMDB)
            var ecmMockedMasterRecordIds = buildService.GetEcmMockMasterRecordId(model.BuildRecordID);
            if (ecmMockedMasterRecordIds == null || ecmMockedMasterRecordIds.Count() == 0)
            {
                logger.LogInformation(
                    "Not updating build milestone status for mocked record in eCM - Could not find an eCM Mocked Master Record ID"
                );
            }
            else
            {
                foreach (int masterRecordId in ecmMockedMasterRecordIds)
                {
                    // Make a call to eCM to update the build status of the mocked eCM record
                    buildService.UpdateEcmBuildMilestone(masterRecordId.ToString(), model.BuildMilestone, model.Comment);
                }
            }

            var br = buildService.GetBuildRecordByBuildRecordId(model.BuildRecordID);
            var pr = productService.GetProductById(br.ProductId);
            var cc = componentService.GetConfigByComponentId(br.ComponentId);
            var cm = componentService.getComponentById(br.ComponentId);
            string packagenumber = br.PackageNumber.Equals(null) ? "" : "." + br.PackageNumber;
            string buildnumber = br.BuildNumber + packagenumber;
            var actionModel = new ActionModel
            {
                ArtifactoryURL = br.BuildArtifactArtifactory?.ArtifactoryUrl,
                AvScanStatus = br.AvScanStatus,
                BuildMilestone = model.BuildMilestone,
                BuildMilestoneId = newBuildMileStoneId,
                BuildNumber = buildnumber,
                BuildRecordId = br.BuildRecordId,
                ComponentId = br.ComponentId,
                ComponentName = cc.ShortName,
                ComponentVersion = cm.ComponentVersion,
                CustomTag = model.CustomTag,
                NewBuildMilestone = model.BuildMilestone,
                ProductId = pr.ProductId,
                ProductName = pr.ProductShortName,
                TagGithub = model.TagGithub,
                Username = claimHandler.GetLoggedInUsername(),
                WhitelistingStatus = br.WhitelistingStatus,
            };
            var promotionState = buildService.GetBuildMilestonePromotionState(newBuildMileStoneId);
            var actionConfigs = buildService.GetMilestoneActionConfigs(promotionState);

            if (actionConfigs != null)
            {
                foreach (var actionConfig in actionConfigs)
                {
                    var action = actionFactory.CreateAction(actionConfig.ClassInfo);
                    var responses = action.Execute(actionModel);
                    buildService.AddActionsToBuildMilestone(id, responses);
                }
            }
            return buildService.GetBuildMilestoneHistory(model.BuildRecordID);
        }

        /// <summary>
        /// Get the build milestone history for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The build milestone history.</returns>
        [HttpGet("BuildMilestoneHistory")]
        [ProducesResponseType(typeof(IEnumerable<BuildMilestoneRecordDto>), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public IEnumerable<BuildMilestoneRecordDto> BuildMilestoneHistory([Required] int buildRecordId)
        {
            buildService.AssertBuildRecordExists(buildRecordId);
            return buildService.GetBuildMilestoneHistory(buildRecordId);
        }

        /// <summary>
        /// Get a list of build milestones to which a build is allowed to progress.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The build milestone progressions.</returns>
        [HttpGet("BuildMilestoneProgressions")]
        [ProducesResponseType(typeof(IEnumerable<BuildMilestoneDto>), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public IEnumerable<BuildMilestoneDto> BuildMilestoneProgressions([Required] int buildRecordId)
        {
            buildService.AssertBuildRecordExists(buildRecordId);
            return buildService.GetBuildMilestoneProgression(buildRecordId);
        }

        /// <summary>
        /// Update the final build result for a build.
        /// </summary>
        /// <param name="model">The build result model.</param>
        [HttpPost("BuildResult")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        public void BuildResult([Required] BuildResultModel model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordID);
            buildService.UpdateBuildWithResult(model.BuildRecordID, model.BuildResult, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Get a high level summary of the build KPI's.
        /// </summary>
        /// <param name="productName">The product name</param>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <param name="buildNumber">The build number of the build to format</param>
        /// <param name="branch">The working branch</param>
        /// <returns>The build report.</returns>
        [HttpGet("HighLevelBuildReport")]
        [ProducesResponseType(typeof(HighLevelBuildReportDto), 200)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public HighLevelBuildReportDto HighLevelBuildReport(
            [Required] string productName,
            [Required] string componentName,
            [Required] string componentVersion,
            [Required] string buildNumber,
            [Required] string branch
        )
        {
            return buildService.GetHighLevelBuildReport(productName, componentName, componentVersion, buildNumber, branch);
        }

        /// <summary>
        /// Mark a build for permanent retention.
        /// </summary>
        /// <param name="model">Retain build model.</param>
        /// <returns>The list of executed milestone actions.</returns>
        [HttpPost("RetainBuildPermanently")]
        [ValidateModelFilter]
        [ProducesResponseType(typeof(IEnumerable<BuildMilestoneActionDto>), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        public IEnumerable<BuildMilestoneActionDto> RetainBuildPermanently([Required] ActionByBuildRecordId model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordId);
            // Update the record
            var responses = buildService.SetRetainPermanentlyFlag(model.BuildRecordId, false).Select(BuildMilestoneActionDto.Create);
            if (responses.Any(r => r.Type == "Error"))
            {
                logger.LogWarning("Finished permanent build retention with errors.");
                throw new RetainedWithErrorsException(responses);
            }
            else if (responses.Any(r => r.Type == "Warning"))
            {
                logger.LogWarning("Finished permanent build retention with warnings.");
                return responses;
            }
            else
            {
                logger.LogInformation("Finished permanent build retention successfully.");
                return responses;
            }
        }

        /// <summary>
        /// Add a log message to a build.
        /// </summary>
        /// <param name="model">The build log model.</param>
        [HttpPost("BuildLog")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        public void BuildLog([Required] BuildLogModel model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordId);
            buildService.CreateBuildLog(model);
        }

        /// <summary>
        /// Get the log messages for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The log messages.</returns>
        [HttpGet("Logs")]
        [ProducesResponseType(typeof(IEnumerable<BuildLogDto>), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public IEnumerable<BuildLogDto> Logs([Required] int buildRecordId)
        {
            buildService.AssertBuildRecordExists(buildRecordId);
            return buildService.GetBuildLogs(buildRecordId);
        }

        /// <summary>
        /// Get the bug tracking information for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The bug tracking information</returns>
        [HttpGet("GetBugTrackingBuildInfo")]
        [ProducesResponseType(typeof(BugTrackingInfoDto), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public BugTrackingInfoDto GetBugTrackingBuildInfo([Required] int buildRecordId)
        {
            return buildService.GetBugTrackingBuildInfo(buildRecordId);
        }

        /// <summary>
        /// Find a list of build records.
        /// </summary>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">(Optional) The component version</param>
        /// <param name="type"> (Optional) The job type. Defaults to Build</param>
        /// <param name="branch"> (Optional) The branch name</param>
        /// <param name="buildNumber"> (Optional) The build number</param>
        /// <param name="packageNumber"> (Optional) The package number</param>
        /// <param name="onlyMaxPackage"> (Optional) Only return the packages with the higest number</param>
        /// <param name="milestoneId"> (Optional) The build milestone ID, a value must be provided if used</param>
        /// <param name="milestoneHistory"> (Optional) The build milestone ID history, a value must be provided if used and milesonetId must be provided</param>
        /// <param name="promotionState"> (Optional) The minimum promotion state of the build</param>
        /// <param name="exactPromotionState"> (Optional) Returns exact promotion state matches instead of minimum promotion state matches. Defaults to 'false'.</param>
        /// <param name="limit"> (Optional) The maximum number of builds to return</param>
        /// <returns>The list of matched builds</returns>
        [HttpGet("BuildRecords")]
        [ProducesResponseType(typeof(IEnumerable<BuildRecordWithComponentAndMilestoneDto>), 200)]
        [SwaggerResponse(400, "Invalid limit.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid milestone.", typeof(ErrorResponse))]
        public IEnumerable<BuildRecordWithComponentAndMilestoneDto> BuildRecords(
            [Required] string componentName,
            string componentVersion = null,
            string type = "Build",
            string branch = "",
            int? buildNumber = null,
            int? packageNumber = null,
            bool onlyMaxPackage = true,
            int milestoneId = 0,
            bool milestoneHistory = false,
            int? promotionState = null,
            bool exactPromotionState = false,
            int? limit = 100
        )
        {
            return buildService.GetBuildRecords(
                componentName,
                componentVersion,
                type,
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
        }

        /// <summary>
        /// Get a list of recently promoted builds.
        /// </summary>
        /// <param name="promotionState">(Optional) The promotion state</param>
        /// <param name="minutes">The minutes since promotion</param>
        /// <param name="type">(Optional) The job type. Defaults to Build</param>
        /// <returns>The list of builds.</returns>
        [HttpGet("GetLatestPromotedBuilds")]
        [ProducesResponseType(typeof(IEnumerable<BuildRecordWithComponentAndMilestoneDto>), 200)]
        [SwaggerResponse(400, "Invalid type.", typeof(ErrorResponse))]
        public IEnumerable<BuildRecordWithComponentAndMilestoneDto> GetLatestPromotedBuilds(
            [Required] int minutes,
            int promotionState = 0,
            string type = "Build"
        )
        {
            return buildService.GetLatestPromotedBuilds(promotionState, minutes, type);
        }

        /// <summary>
        /// Get a list of recently promoted builds.
        /// </summary>
        /// <param name="minutes">The minutes since promotion</param>
        /// <param name="type">(Optional) The job type. Defaults to Build</param>
        /// <returns>The list of build records.</returns>
        [HttpGet("GetLatestBuildMilestones")]
        [ProducesResponseType(typeof(IEnumerable<BuildRecordWithComponentAndMilestoneDto>), 200)]
        [SwaggerResponse(400, "Invalid type.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        public IEnumerable<BuildRecordWithComponentAndMilestoneDto> GetLatestBuildMilestones([Required] int minutes, string type = "Build")
        {
            return buildService.GetLatestBuildMilestones(minutes, type);
        }

        /// <summary>
        /// Get a list of milestones for a component.
        /// </summary>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <returns>The list of build milestones.</returns>
        [HttpGet("GetBuildMilestones")]
        [ProducesResponseType(typeof(IEnumerable<BuildMilestoneDto>), 200)]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        public IEnumerable<BuildMilestoneDto> GetBuildMilestones([Required] string componentName, [Required] string componentVersion)
        {
            return buildService.GetBuildMilestones(componentName, componentVersion);
        }

        /// <summary>
        /// Search for a build.
        /// </summary>
        /// <param name="productName">The product name</param>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <param name="milestone">The minimum build milestone under which to search</param>
        /// <param name="useExactMilestone">If true, use the milestone paramater. If false, return the build at the highest milestone</param>
        /// <returns>Details of the requested build.</returns>
        [HttpGet("BuildSearch")]
        [ProducesResponseType(typeof(BuildSearchResponseDto), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public BuildSearchResponseDto BuildSearch(
            [Required] string productName,
            [Required] string componentName,
            [Required] string componentVersion,
            [Required] string milestone,
            bool useExactMilestone = false
        )
        {
            return buildService.SearchLatestBuild(productName, componentName, componentVersion, milestone, useExactMilestone);
        }

        /// <summary>
        /// Search for a build.
        /// </summary>
        /// <param name="productName">The product name</param>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <param name="milestone">The minimum build milestone under which to search. Defaults to BUILD PASSED</param>
        /// <param name="buildNumber">The build number. Defaults to null</param>
        /// <param name="type">The job type eg. Build, Package. Defaults to Build</param>
        /// <param name="packageType">The package type. Defaults to blank</param>
        /// <param name="packageNumber">The package number. Defaults to null</param>
        /// <param name="useExactMilestone">If true then use the exact build milestone promotion state, else look for records with promotion state higher than the milestone. Default is true</param>
        /// <returns>The matched build record.</returns>
        [HttpGet("BuildSearchByType")]
        [ProducesResponseType(typeof(BuildRecordDto), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Milestone not found.", typeof(ErrorResponse))]
        public BuildRecordDto BuildSearchByType(
            [Required] string productName,
            [Required] string componentName,
            [Required] string componentVersion,
            string milestone = "BUILD PASSED",
            int? buildNumber = null,
            string type = "Build",
            string packageType = "",
            int? packageNumber = null,
            bool useExactMilestone = true
        )
        {
            return buildService.SearchBuildRecord(
                productName,
                componentName,
                componentVersion,
                milestone,
                buildNumber,
                type,
                packageType,
                packageNumber,
                useExactMilestone
            );
        }

        /// <summary>
        /// Gets builds for a component.
        /// </summary>
        /// <param name="componentName">The component name.</param>
        /// <param name="type">The job type. Defaults to Build.</param>
        /// <param name="promotionState">The minimum promotion state of the builds.</param>
        /// <returns>The list of build numbers prepended by version</returns>
        [HttpGet("GetBuildsByComponentForAllVersion")]
        [ProducesResponseType(typeof(IEnumerable<string>), 200)]
        [SwaggerResponse(400, "Invalid type.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        public IEnumerable<string> GetBuildsByComponentForAllVersion(
            [Required] string componentName,
            string type = "Build",
            int promotionState = 0
        )
        {
            return buildService.GetBuildNumbersWithVersionForComponent(componentName, type, promotionState);
        }

        /// <summary>
        /// Gets builds with their ID's for a component.
        /// </summary>
        /// <param name="componentName">The component name.</param>
        /// <param name="type">The job type. Defaults to Build.</param>
        /// <param name="promotionState">The minimum promotion state of the builds.</param>
        /// <returns>The list of build numbers and their associated build record ids.</returns>
        [HttpGet("GetBuildsWithIDsByComponentForAllVersions")]
        [ProducesResponseType(typeof(IEnumerable<BuildIdAndVersionDto>), 200)]
        [SwaggerResponse(400, "Invalid type.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        public IEnumerable<BuildIdAndVersionDto> GetBuildsWithIDsByComponentForAllVersions(
            [Required] string componentName,
            string type = "Build",
            int promotionState = 0
        )
        {
            return buildService.GetBuildsWithIDsForComponents(componentName, type, promotionState);
        }

        /// <summary>
        /// Update the whitelisting status for a build.
        /// </summary>
        /// <param name="model">Whitelisting status model.</param>
        [HttpPost("UpdateWhitelistStatus")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid status.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid transition.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        public void UpdateWhitelistStatus([Required] WhitelistingStatusModel model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordID);
            var requested = buildService.GetWhitelistingStatusByName(model.WhitelistingStatus);
            if (requested == null)
            {
                throw new BadRequestException($"Invalid whitelisting status '{model.WhitelistingStatus}'.");
            }
            var current = buildService.GetWhitelistingStatus(model.BuildRecordID);
            // If the current whitelisting status is null then allow the update
            if (current != null)
            {
                // Check if transition is allowed
                if (current.NextMaxPromotionState < requested.PromotionState)
                {
                    throw new BadRequestException($"Can't move whitelisting status from '{current.Name}' to '{requested.Name}'.");
                }
            }
            buildService.UpdateWhitelistingStatus(model.BuildRecordID, requested.Id, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Update the av scan status for a build.
        /// </summary>
        /// <param name="model">The AV scan status model.</param>
        [HttpPost("AvScanStatus")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid status.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid transition.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        public void AvScanStatus([Required] AvScanStatusModel model)
        {
            var record = buildService.GetBuildRecordByBuildRecordId(model.BuildRecordId);
            if (record == null)
            {
                throw new BuildNotFoundException(model.BuildRecordId);
            }
            // Get the domain for av scan
            var avscandomain = int.Parse(radarConfiguration.AVScanStatusDomain);
            // Get list of allowed statuses
            var statuses = systemService.GetEnumeratesByDomain(avscandomain);
            var nextStatus = statuses.SingleOrDefault(s => s.Text.ToLower().Trim() == model.Status.ToLower().Trim());
            // Check if the requested status is valid
            if (nextStatus == null)
            {
                throw new BadRequestException($"Av scan status '{model.Status}' is not valid.");
            }
            if (!string.IsNullOrEmpty(record.AvScanStatus))
            {
                // check if the transition is valid
                var currentStatus = statuses.SingleOrDefault(s => s.Text.Trim().ToLower() == record.AvScanStatus.Trim().ToLower());
                if (currentStatus != null && currentStatus.PromotionState >= nextStatus.PromotionState)
                {
                    throw new BadRequestException($"Cannot move from status '{currentStatus.Text.Trim()}' to '{nextStatus.Text.Trim()}'.");
                }
            }
            buildService.UpdateAvScanStatus(model.BuildRecordId, nextStatus.Text.Trim(), nextStatus.PromotionState ?? 0, model.Error);
        }

        /// <summary>
        /// Add a build node record to a build.
        /// </summary>
        /// <param name="model">The build node model.</param>
        [HttpPost("Node")]
        [ValidateModelFilter]
        [ProducesResponseType(typeof(NodeIdDto), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        public NodeIdDto Node([Required] NodeModel model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordID);
            int id = buildService.CreateBuildNode(model, claimHandler.GetLoggedInUserId());
            return new NodeIdDto { NodeId = id };
        }

        /// <summary>
        /// Update av scan dat version for a build.
        /// </summary>
        /// <param name="model">The av scan dat version model.</param>
        [HttpPost("AntivirusDatVer")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        public void AntivirusDatVer([Required] AvScanDatVersionModel model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordId);
            buildService.UpdateAvDatVersion(model.BuildRecordId, model.Version);
        }

        /// <summary>
        /// Returns a filtered, sorted and paginated list of builds by component.
        /// </summary>
        /// <param name="request">The request object</param>
        /// <returns>
        /// A high level list of builds related to a particular component.
        /// </returns>
        [HttpPost("GetBuildsForComponent")]
        [ValidateModelFilter]
        [AllowEveryone]
        [ProducesResponseType(typeof(BuildsForComponentDto), 200)]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        public BuildsForComponentDto GetBuildsForComponent([Required] GetBuildsByComponentModel request)
        {
            var compConfig = componentService.GetComponentConfig(request.Product, request.Component);
            if (compConfig == null)
            {
                throw new NotFoundException($"Component '{request.Component}' with product '{request.Product}' not found.");
            }
            else
            {
                return buildService.GetBuildsForComponent(compConfig.Id, request);
            }
        }

        /// <summary>
        /// Returns a filtered, sorted and paginated list of builds by component version.
        /// </summary>
        /// <param name="request">The request object</param>
        /// <returns>
        /// A high level list of builds related to a particular component version.
        /// </returns>
        [HttpPost("GetBuildsForComponentVersion")]
        [ValidateModelFilter]
        [AllowEveryone]
        [ProducesResponseType(typeof(BuildsForComponentDto), 200)]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        public BuildsForComponentDto GetBuildsForComponentVersion([Required] GetBuildsByVersionModel request)
        {
            var component = componentService.GetComponent(request.Product, request.Component, request.Version);
            if (component == null)
            {
                throw new NotFoundException(
                    "Component '"
                        + request.Component
                        + "' with version '"
                        + request.Version
                        + "' for product '"
                        + request.Product
                        + "' not found."
                );
            }
            else
            {
                return buildService.GetBuildsForComponentVersion(component.ComponentId, request);
            }
        }

        /// <summary>
        /// Reads the console log text from the Jenkins build, if it exists, corresponding to the provided build record.
        /// </summary>
        /// <param name="buildRecordId">Build record ID for which to retrieve the console log</param>
        /// <param name="start">
        /// The byte offset at which to start reading the log.
        /// See: https://github.com/jenkinsci/jenkins/blob/22aa2e6e766074d11249893e3f35e0b99e20d3d0/core/src/main/resources/hudson/model/Run/_api.jelly#L44
        /// </param>
        /// <returns>
        /// The HTTP response being forwarded from Jenkins.
        /// Responses with status 200 OK will produce content type 'text/plain'.
        /// Responses with non-200 statuses will produce content type 'application/json', although the actual
        /// JSON payload may differ between errors depending on whether they are returned by radar or jetty.
        /// </returns>
        [HttpGet("ConsoleLog")]
        [ProducesResponseType(typeof(HttpResponseMessage), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Server not available.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Log not available.", typeof(ErrorResponse))]
        public IActionResult ConsoleLog([Required] int buildRecordId, long start = 0)
        {
            var buildRecord = buildService.GetBuildRecordByBuildRecordId(buildRecordId);
            if (buildRecord == null)
            {
                throw new BuildNotFoundException(buildRecordId);
            }
            var created = provisioningService.GetServerCreationTime(buildRecordId);
            if (created == null)
            {
                throw new BadRequestException("The product does not have a server associated with it.");
            }
            else if (buildRecord.CreatedOn < created)
            {
                throw new BadRequestException($"Product server has been re-provisioned since build record '{buildRecordId}' was created.");
            }
            var status = productService.GetServerStatus(buildRecord.ProductId);
            if (status != "ready")
            {
                throw new InvalidServerStatusException(status);
            }
            var product = productService.GetProductById(buildRecord.ProductId);
            var message = jenkinsService.GetConsoleLogResponse(
                product.ProductShortName,
                $"{buildRecord.BuildUrl}/cleanLogText/progressiveText?start={start}"
            );
            return new HttpResponseMessageResult(message);
        }

        /// <summary>
        /// Gets build parameters.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The list of build parameters.</returns>
        [HttpGet("GetParameters")]
        [ProducesResponseType(typeof(IEnumerable<BuildParameterDto>), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public IEnumerable<BuildParameterDto> GetParameters([Required] int buildRecordId)
        {
            buildService.AssertBuildRecordExists(buildRecordId);
            return buildService.GetBuildParameters(buildRecordId);
        }

        /// <summary>
        /// Get a build by Guid.
        /// </summary>
        /// <param name="guid">The build guid.</param>
        /// <returns>The build.</returns>
        [HttpGet("GetBuildByGuid")]
        [ProducesResponseType(typeof(BuildRecordDto), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public BuildRecordDto GetBuildByGuid([Required] string guid)
        {
            return buildService.GetBuildByGuid(guid);
        }

        /// <summary>
        /// Marks a set of build records as cleaned up.
        /// </summary>
        /// <param name="buildRecordIds">The IDs of the build records to set as cleaned up.</param>
        [HttpPost("CleanUp")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Invalid request.", typeof(ErrorResponse))]
        public void CleanUp([Required] int[] buildRecordIds)
        {
            if (buildRecordIds == null)
            {
                throw new BadRequestException("Invalid cleanup request");
            }
            var cleanUpUserId = claimHandler.GetLoggedInUserId();
            buildService.CleanUp(buildRecordIds, cleanUpUserId);
        }

        /// <summary>
        /// Create a new build record.
        /// </summary>
        /// <param name="model">The build record.</param>
        /// <returns>
        /// The build number, package number and build record id.
        /// </returns>
        [HttpPost("Create")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ProductNameInModel, "ProductName")]
        [ProducesResponseType(typeof(BuildNumberDto<int>), 200)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid type.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid artifacts record.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Build already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Package already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Artifactory instance not found.", typeof(ErrorResponse))]
        public BuildNumberDto<int> Create([Required] CreateBuildRecordModel model)
        {
            /*
                * Some build system have different taxonomy than Radar.
                * In those cases Radar has mappers to figure out how to map the taxonomy
                * If a mapper does not exist for the build system then the code continues as normal
            */
            var mappers = taxonomyConfiguration
                .Mappers.Split(':')
                .Select(part => part.Split(','))
                .ToDictionary(split => split[0], split => split[1]);
            var buildSystemMapper = mappers.SingleOrDefault(m => m.Key.ToLower() == model.BuildSystemName.ToLower());
            if (!buildSystemMapper.Equals(default(KeyValuePair<string, string>)))
            {
                var taxonomyMapperModel = new TaxonomyMapperModel { Product = model.ProductName, Component = model.ComponentName };
                //There is a match and we can load the mapper implementation
                var mapper = mapperFactory.CreateInstance(buildSystemMapper.Value);
                var radarTaxonomyModel = mapper.Map(taxonomyMapperModel);
                if (radarTaxonomyModel == null)
                {
                    throw new NotFoundException(
                        $"Found a taxonomy mapper for build system '{model.BuildSystemName}' but could not find the product and component in Radar."
                    );
                }
                model.ProductName = radarTaxonomyModel.Product;
                model.ComponentName = radarTaxonomyModel.Component;
            }

            //Validate product exists
            var product = productService.GetProductByShortName(model.ProductName);
            if (product == null)
            {
                throw new NotFoundException("product", model.ProductName);
            }
            //Validate component exists
            var componentConfig = product.ComponentConfigs.SingleOrDefault(c => c.ShortName.ToLower() == model.ComponentName.ToLower());
            if (componentConfig == null)
            {
                throw new NotFoundException(
                    $"Product '{model.ProductName}' does not have a component with short name '{model.ComponentName}'."
                );
            }

            //Validate component version exists and if not create it
            var component = product.Components.SingleOrDefault(c =>
                c.ComponentVersion == model.ComponentVersion && c.ComponentName.ToLower() == model.ComponentName.ToLower()
            );
            if (component == null)
            {
                component = ComponentDto.Create(
                    componentService.CreateNewComponent(
                        new Component
                        {
                            ComponentConfigId = componentConfig.Id,
                            ComponentVersion = model.ComponentVersion,
                            ProductId = product.ProductID,
                            Active = 1,
                        }
                    )
                );
            }

            //Validate type of build is valid
            //if type is not passed in then use default value
            if (string.IsNullOrWhiteSpace(model.Type) || model.Type.ToLower().Equals("default"))
            {
                model.Type = "Default";
                model.PackageNumber = null;
            }
            else if (model.Type.ToLower().Equals("build"))
            {
                model.Type = "Build";
                model.PackageNumber = null;
            }
            else if (model.Type.ToLower().Equals("buildandpackage"))
            {
                model.Type = "BuildAndPackage";
                model.PackageNumber = 1;
            }
            else if (model.Type.ToLower().Equals("package"))
            {
                model.Type = "Package";
                if (model.PackageNumber == null)
                {
                    throw new BadRequestException("Package number is required for type package.");
                }
            }
            else
            {
                throw new BadRequestException($"Type '{model.Type}' is not recognized.");
            }
            //Validate build number
            var existingBuild = buildService.GetBuildRecord(product.ProductID, component.ComponentID, model.BuildNumber, null);
            if (new List<string> { "Default", "Build", "BuildAndPackage" }.Contains(model.Type))
            {
                //Ensure that the build number does not exist
                if (existingBuild != null)
                {
                    throw new BadRequestException("The build record already exists for this component.");
                }
            }
            else
            {
                //Type package - ensure that the build number exists
                if (existingBuild == null)
                {
                    throw new BadRequestException($"A build with number '{model.BuildNumber}' does not exist.");
                }
            }

            //Validate package number if any
            if (model.Type == "Package")
            {
                var existingPackage = buildService.GetBuildRecord(
                    product.ProductID,
                    component.ComponentID,
                    model.BuildNumber,
                    model.PackageNumber
                );
                if (existingPackage != null)
                {
                    throw new BadRequestException($"A package with number '{model.BuildNumber}.{model.PackageNumber}' already exists.");
                }
            }
            // Assign branch and, if not passed in, use default value
            if (string.IsNullOrEmpty(model.Branch))
            {
                model.Branch = "N/A";
            }

            //Validate milestone history
            var bmRecords = buildService.GetBuildMilestonesHistoryFromModel(model.BuildMilestoneHistory);

            //Validate current milestone
            int milestoneId = buildService.GetBuildMilestoneId(model.BuildMilestone);
            if (!bmRecords.Select(r => r.NewBuildMilestoneId).Contains(milestoneId))
            {
                var timestamp = DateTime.UtcNow;
                bmRecords = bmRecords.Append(
                    new BuildMilestonesRecord
                    {
                        PreviousBuildMilestoneId = bmRecords.Select(r => r.NewBuildMilestoneId).LastOrDefault(1),
                        NewBuildMilestoneId = milestoneId,
                        Comment = "System generated milestone",
                        CreatedOn = timestamp,
                        Timestamp = backendHelper.GetTimestamp(timestamp),
                        Username = claimHandler.GetLoggedInUsername(),
                    }
                );
            }

            int artifactoryInstanceId = 0;
            //Validate artifactLocation or Artifactory
            if (model.BuildArtifactArtifactory != null)
            {
                if (
                    string.IsNullOrEmpty(model.BuildArtifactArtifactory.ArtifactoryBuildURL)
                    || string.IsNullOrEmpty(model.BuildArtifactArtifactory.ArtifactoryServer)
                    || string.IsNullOrEmpty(model.BuildArtifactArtifactory.ArtifactoryURL)
                    || string.IsNullOrEmpty(model.BuildArtifactArtifactory.ArtifactsRoot)
                )
                {
                    throw new BadRequestException(
                        "Please populate all ArtifactoryBuildURL, ArtifactoryServer, ArtifactoryURL and ArtifactsRoot for buildArtifactArtifactory."
                    );
                }
                //Validate Artifactory Instance
                var ai = artifactoryInstanceService.GetArtifactoryInstanceByUrl(model.BuildArtifactArtifactory.ArtifactoryServer);
                if (ai == null)
                {
                    throw new NotFoundException(
                        $"Can't find an artifactory instance with url '{model.BuildArtifactArtifactory.ArtifactoryServer}'."
                    );
                }
                artifactoryInstanceId = ai.Id;
                //Only allow either artifactory or a fileshare to be set
                model.BuildArtifactFileshare = null;
            }
            else if (model.BuildArtifactFileshare != null)
            {
                if (
                    string.IsNullOrEmpty(model.BuildArtifactFileshare.Server)
                    || string.IsNullOrEmpty(model.BuildArtifactFileshare.RelativePath)
                )
                {
                    throw new BadRequestException("Please populate both Server and RelativePath for buildArtifactFileshare.");
                }
            }

            //Create records
            var nowDt = timeProvider.GetUtcNow().UtcDateTime;
            var buildRecord = new BuildRecord
            {
                ProductId = product.ProductID,
                ComponentId = component.ComponentID,
                BuildNumber = model.BuildNumber,
                PackageNumber = model.PackageNumber,
                Branch = model.Branch,
                BuildMilestone = milestoneId,
                BuildUrl = model.BuildUrl,
                BuildResult = model.BuildResult,
                Type = model.Type,
                BuildSystemJobName = string.IsNullOrEmpty(model.BuildSystemJobName)
                    ? string.Format("{0}-{1}-{2}", model.BuildSystemName, model.BuildSystemVersion, component.ComponentName)
                    : model.BuildSystemJobName,
                CreatedBy = claimHandler.GetLoggedInUserId(),
                CreatedOn = nowDt,
                UpdatedBy = claimHandler.GetLoggedInUserId(),
                UpdatedOn = nowDt,
                TimeStamp = backendHelper.GetTimestamp(nowDt),
            };
            var bom = new Bom
            {
                BuildSystem = model.BuildSystemName.Trim(),
                BuildSystemVersion = model.BuildSystemVersion,
                OriginalIdentifier = model.OriginalIdentifier,
                BomLocked = model.BOMLocked == false ? (int?)null : 1,
                BomType = "BuildSystem Environment",
            };
            BuildArtifactArtifactory buildArtifactArtifactory;
            if (model.BuildArtifactArtifactory != null)
            {
                buildArtifactArtifactory = new BuildArtifactArtifactory
                {
                    ArtifactoryBuildUrl = model.BuildArtifactArtifactory.ArtifactoryBuildURL,
                    ArtifactoryInstanceId = artifactoryInstanceId,
                    ArtifactoryUrl = model.BuildArtifactArtifactory.ArtifactoryURL,
                    ArtifactsRoot = model.BuildArtifactArtifactory.ArtifactsRoot,
                    CreatedBy = claimHandler.GetLoggedInUserId(),
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                };
            }
            else
            {
                buildArtifactArtifactory = null;
            }
            BuildArtifactFileshare buildArtifactFileshare = null;
            if (model.BuildArtifactFileshare != null)
            {
                buildArtifactFileshare = backendHelper.GetNormalisedArtifactFileshare(
                    model.BuildArtifactFileshare,
                    claimHandler.GetLoggedInUserId()
                );
            }

            int buildRecordId = buildService.SaveBuildData(buildRecord, bom, bmRecords, buildArtifactArtifactory, buildArtifactFileshare);
            return new BuildNumberDto<int>
            {
                BuildNumber = model.BuildNumber.ToString(),
                BuildRecordID = buildRecordId,
                PackageNumber = model.PackageNumber.HasValue ? model.PackageNumber.Value.ToString() : "",
            };
        }

        /// <summary>
        /// Sets the S3 copied flag for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        [HttpPost("SetS3Copied")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public void SetS3Copied([Required] int buildRecordId)
        {
            buildService.AssertBuildRecordExists(buildRecordId);
            buildService.SetS3Copied(buildRecordId, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Update the build comment
        /// </summary>
        /// <param name="model">The build record id and comment</param>
        [HttpPost("Note")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        public void Note([Required] BuildNoteModel model) => buildService.SetComment(model.BuildRecordId, model.Note);

        /// <summary>
        /// Re-schedule the av scan for a build
        /// </summary>
        /// <param name="model">Build record model</param>
        [HttpPost("RescheduleAvScan")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid av scan status.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        public void RescheduleAvScan([Required] ActionByBuildRecordId model) => avScanService.TriggerScan(model.BuildRecordId);
    }
}
