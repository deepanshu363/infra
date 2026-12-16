using RadarBackend.Configuration;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Services;

namespace RadarBackend.Actions.impl
{
    public class TagGithub(
        IBomService bomService,
        IIntegrationConfiguration configuration,
        ILogger<TagGithub> logger,
        TimeProvider timeProvider
    ) : BaseAction(timeProvider)
    {
        private const string Name = nameof(TagGithub);

        public override IEnumerable<BuildMilestonesAction> Execute(ActionModel model)
        {
            try
            {
                if (configuration.TagGithubStatus == "on")
                {
                    if (model.TagGithub == true)
                    {
                        var tagName = model.CustomTag;
                        if (string.IsNullOrEmpty(tagName))
                        {
                            //Create tag name if a custom one has not been passed in
                            tagName =
                                model.ProductName.Replace(" ", "_")
                                + "_"
                                + model.ComponentName
                                + "_v"
                                + model.ComponentVersion
                                + "_b"
                                + model.BuildNumber;
                        }
                        var codeExports = bomService.GetFlatGitCodeExports(model.BuildRecordId);
                        foreach (var codeExport in codeExports)
                        {
                            var error = bomService.TagGitCodeExport(codeExport, tagName);
                            if (!string.IsNullOrEmpty(error))
                            {
                                return Error(Name, error);
                            }
                        }
                        return Info(Name, $"Successfully tagged build in GitHub with tag '{tagName}'.");
                    }
                    else
                    {
                        return Info(Name, "GitHub tagging not requested");
                    }
                }
                else
                {
                    return Warning(Name, "GitHub tagging disabled in configuration");
                }
            }
            catch (Exception ex)
            {
                logger.LogError(ex, "Error while tagging github.");
                return Error(Name, ex);
            }
        }
    }
}
