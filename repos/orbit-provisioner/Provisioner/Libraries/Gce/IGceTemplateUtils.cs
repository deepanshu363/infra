using Google.Cloud.Compute.V1;
using Provisioner.Models;

namespace Provisioner.Libraries.Gce
{
    public interface IGceTemplateUtils
    {
        InstanceTemplate GetInstanceTemplate(string templateName);
        IEnumerable<OrbitTemplate> GetOrbitTemplates();
        IEnumerable<OrbitTemplate> ParseTemplates(IEnumerable<InstanceTemplate> templates);
    }
}
