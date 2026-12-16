using System.Reflection;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Exceptions.impl;
using RadarBackend.Services;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Version controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class VersionController(IBuildService buildService, IProductService productService) : BaseController
    {
        /// <summary>
        /// Returns the radar backend api version.
        /// </summary>
        /// <returns>The radar backend api version.</returns>
        [HttpGet("Version")]
        public string Version()
        {
            var version = Assembly.GetExecutingAssembly().GetName().Version;
            if (version == null)
            {
                throw new ArgumentNullException("version");
            }
            return version.ToString();
        }

        /// <summary>
        /// Returns the pipeline common version.
        /// </summary>
        /// <returns>The pipeline common version.</returns>
        [HttpGet("PipelineCommon")]
        public string PipelineCommon()
        {
            var servers = productService.GetServers();
            var latestServer = servers.Where(s => s.TemplateName == "OrbitJenkins").OrderByDescending(s => s.CreatedOn).FirstOrDefault();
            if (latestServer == null)
            {
                throw new NotFoundException("Server not found.");
            }
            int lastDotIndex = latestServer.TemplateVersion.LastIndexOf('.');
            string buildVersion = latestServer.TemplateVersion.Substring(0, lastDotIndex);
            int buildNumber = int.Parse(latestServer.TemplateVersion.Substring(lastDotIndex + 1));
            var templateBuild = buildService.GetBuildRecord("jenkins-templates", buildVersion, buildNumber, null, "Build");
            if (templateBuild == null)
            {
                throw new NotFoundException("build for template", latestServer.TemplateVersion, "version");
            }
            var parameters = buildService.GetBuildParameters(templateBuild.BuildRecordID);
            var parameter = parameters.SingleOrDefault(p => p.Name == "PIPELINE_COMMON_VERSION");
            if (parameter == null)
            {
                throw new NotFoundException("parameter for build", templateBuild.BuildRecordID);
            }
            return parameter.Value;
        }
    }
}
