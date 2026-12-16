using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Models.Local;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Local.Trigger;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Jenkins;
using RadarBackend.Models.Output.Trigger;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Job trigger config controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class JobTriggerConfigController(
        IJobTriggerConfigService _jobTriggerConfigService,
        IBuildSystemJobService _buildSystemJobService,
        IJenkinsService _jenkinsService,
        IProductService _productService
    ) : BaseController
    {
        /// <summary>
        /// Get the triggers for a product.
        /// </summary>
        /// <param name="productId">The product id.</param>
        /// <returns>The list of triggers and parameter configurations.</returns>
        [HttpGet("Triggers")]
        [ProducesResponseType(typeof(TriggersDto), 200)]
        public TriggersDto Triggers([Required] int productId) =>
            new TriggersDto
            {
                Triggers = _jobTriggerConfigService.getJobTriggerConfigsByProductId(productId),
                Configs = _jobTriggerConfigService.getAllParameterConfigs(),
            };

        /// <summary>
        /// Get the job triggers for a product.
        /// </summary>
        /// <param name="productId">The product id.</param>
        /// <returns>The list of job triggers.</returns>
        [HttpGet("JobTriggerConfig")]
        [ProducesResponseType(typeof(IEnumerable<TriggerDto>), 200)]
        public IEnumerable<TriggerDto> JobTriggerConfig([Required] int productId) =>
            _jobTriggerConfigService.getJobTriggerConfigsByProductId(productId);

        /// <summary>
        /// Get the job trigger parameter configurations.
        /// </summary>
        /// <returns>
        /// The list of all job trigger parameter configurations.
        /// </returns>
        [HttpGet("JobTriggerParameterConfigs")]
        [ProducesResponseType(typeof(IEnumerable<string>), 200)]
        public IEnumerable<string> JobTriggerParameterConfigs() => _jobTriggerConfigService.getAllParameterConfigs();

        /// <summary>
        /// Get all available branches for a mb job
        /// </summary>
        /// <returns>
        /// A list of all branches
        /// </returns>
        [HttpGet("GetJobBranches")]
        [ProducesResponseType(typeof(IEnumerable<string>), 200)]
        [SwaggerResponse(404, "Job not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Not a multi-branch pipeline.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "No server for product.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        public IEnumerable<string> GetJobBranches([Required] int id)
        {
            var job = _buildSystemJobService.GetFlatJob(id);
            if (job == null)
            {
                throw new NotFoundException("job", id);
            }
            if (job.Job.Type.ToLower().Trim() != "mb pipeline")
            {
                throw new BadRequestException("The job is not a multi branch pipeline job.");
            }
            var status = _productService.GetServerStatus(job.Product.ProductId);
            if (status != "ready")
            {
                throw new InvalidServerStatusException(status);
            }
            return _jenkinsService.GetBranches(job);
        }

        /// <summary>
        /// Get all available parameters for a job.
        /// </summary>
        /// <returns>The list of parameters.</returns>
        [HttpGet("GetJobParameters")]
        [ProducesResponseType(typeof(JenkinsJobUrlAndParamsDto), 200)]
        [SwaggerResponse(404, "Job not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "No server for product.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        public JenkinsJobUrlAndParamsDto GetJobParameters([Required] int id, string? branch = null)
        {
            var job = _buildSystemJobService.GetJob(id);
            var status = _productService.GetServerStatus(job.ProductId);
            if (status != "ready")
            {
                throw new InvalidServerStatusException(status);
            }
            var result = _jenkinsService.GetJobUrlAndParameters(job.ProductShortName, job.ComponentConfigShortName, job.Name, branch);
            return JenkinsJobUrlAndParamsDto.Create(result);
        }

        /// <summary>
        /// Create a new job trigger config.
        /// </summary>
        /// <param name="model">The job trigger config model.</param>
        [HttpPost("JobTriggerConfig")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildSystemJobIdInModel, "TargetJobId")]
        [ProducesResponseType(typeof(TriggerDto), 200)]
        [SwaggerResponse(404, "Job not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Missing branch name.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Trigger already exists.", typeof(ErrorResponse))]
        public TriggerDto JobTriggerConfig([Required] CreateTriggerModel model)
        {
            var buildSystemJob = _buildSystemJobService.GetJob(model.TargetJobId);
            if (buildSystemJob.Type == "mb pipeline" && string.IsNullOrEmpty(model.TargetBranch))
            {
                throw new BranchMissingException(buildSystemJob.Name);
            }
            if (_jobTriggerConfigService.ExistsInProduct(0, model.Name, model.SourceConfigId))
            {
                throw new AlreadyExistsException("trigger", model.Name);
            }
            return _jobTriggerConfigService.createJobTriggerConfig(model);
        }

        /// <summary>
        /// Edit a job trigger config.
        /// </summary>
        /// <param name="model">The job trigger config model.</param>
        [HttpPost("EditJobTriggerConfig")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.JobTriggerConfigIdInModel, "Id")]
        [ProducesResponseType(typeof(TriggerDto), 200)]
        [SwaggerResponse(404, "Trigger not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Job not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Missing branch name.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Trigger already exists.", typeof(ErrorResponse))]
        public TriggerDto EditJobTriggerConfig([Required] EditTriggerModel model)
        {
            if (!_jobTriggerConfigService.Exists(model.Id))
            {
                throw new NotFoundException("trigger", model.Id);
            }
            //Check if BuildSystem job id exists
            var buildSystemJob = _buildSystemJobService.GetJob(model.TargetJobId);
            if (buildSystemJob.Type == "mb pipeline" && string.IsNullOrEmpty(model.TargetBranch))
            {
                throw new BranchMissingException(buildSystemJob.Name);
            }
            if (_jobTriggerConfigService.ExistsInProduct(model.Id, model.Name, model.SourceConfigId))
            {
                throw new AlreadyExistsException("trigger", model.Name);
            }
            return _jobTriggerConfigService.editJobtriggerConfig(model);
        }

        /// <summary>
        /// Delete a job trigger config.
        /// </summary>
        /// <param name="model">The job trigger config model.</param>
        [HttpPost("DeleteJobTriggerConfig")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.JobTriggerConfigIdInModel, "Id")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Trigger not found.", typeof(ErrorResponse))]
        public void DeleteJobTriggerConfig([Required] DeleteByIdModel model)
        {
            if (!_jobTriggerConfigService.Exists(model.Id))
            {
                throw new NotFoundException("trigger", model.Id);
            }
            _jobTriggerConfigService.deleteJobTriggerConfigById(model.Id);
        }
    }
}
