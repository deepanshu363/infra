using Google.Cloud.Compute.V1;

namespace Provisioner.Libraries
{
    public interface ITemplateUtils
    {
        Instance ConfigureInstanceResource(
            string size,
            string instanceName,
            InstanceTemplate instanceTemplate
        );
    }
}
