using Google.Cloud.Compute.V1;
using Provisioner.Models;

namespace Provisioner.Libraries.Gce.impl
{
    public class GceTemplateUtils(
        RegionInstanceTemplatesClient client,
        ISettings settings,
        ILogger<GceTemplateUtils> logger
    ) : IGceTemplateUtils
    {
        public InstanceTemplate GetInstanceTemplate(string templateName)
        {
            logger.LogDebug("Getting instance template.");
            GetRegionInstanceTemplateRequest request = new()
            {
                Project = settings.GcpProjectId,
                Region = settings.GcpRegion,
                InstanceTemplate = templateName,
            };
            var template = client.Get(request);
            logger.LogDebug("Received instance template.");
            return template;
        }

        public IEnumerable<OrbitTemplate> GetOrbitTemplates()
        {
            logger.LogDebug("Getting orbit templates.");
            ListRegionInstanceTemplatesRequest request = new()
            {
                Project = settings.GcpProjectId,
                Region = settings.GcpRegion,
            };
            var allTemplates = client.List(request);
            logger.LogDebug("Received orbit templates.");
            return ParseTemplates(allTemplates);
        }

        public IEnumerable<OrbitTemplate> ParseTemplates(IEnumerable<InstanceTemplate> templates)
        {
            return templates
                // Filter out deprecated and unlabelled templates.
                .Where(t =>
                    t.Properties?.Labels != null
                    && t.Properties.Labels.ContainsKey("name")
                    && t.Properties.Labels.ContainsKey("version")
                    && !t.Properties.Labels.ContainsKey("deprecated")
                )
                // Group by name and process groups individually
                .GroupBy(t => t.Properties.Labels["name"])
                .Select(group =>
                {
                    var templateName = group.Key;
                    var sortedVersions = group
                        .Select(t => t.Properties.Labels["version"].Replace("-", "."))
                        .OrderByDescending(v =>
                        {
                            var parts = v.Split('.')
                                .Select(part => int.TryParse(part, out int intPart) ? intPart : 0)
                                .ToArray();
                            return (
                                parts.ElementAtOrDefault(0),
                                parts.ElementAtOrDefault(1),
                                parts.ElementAtOrDefault(2),
                                parts.ElementAtOrDefault(3),
                                parts.ElementAtOrDefault(4)
                            );
                        })
                        .ToList();
                    var isProd = settings.OrbitEnvironment == "prod";
                    return new OrbitTemplate
                    {
                        Name = templateName,
                        Snapshots = isProd ? [] : sortedVersions,
                        Released = isProd ? sortedVersions : [],
                    };
                })
                .OrderBy(t => t.Name)
                .ToList();
        }
    }
}
