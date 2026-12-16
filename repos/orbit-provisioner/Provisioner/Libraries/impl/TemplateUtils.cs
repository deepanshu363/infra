using Google.Cloud.Compute.V1;
using Provisioner.Config;

namespace Provisioner.Libraries.impl
{
    public class TemplateUtils(ISettings settings) : ITemplateUtils
    {
        public Instance ConfigureInstanceResource(
            string size,
            string instanceName,
            InstanceTemplate instanceTemplate
        )
        {
            var vmConfiguration = VmConfiguration.Get(size);
            var rmTags = instanceTemplate.Properties.ResourceManagerTags;
            var instanceResource = new Instance
            {
                Name = instanceName,
                MachineType =
                    $"projects/{settings.GcpProjectId}/zones/{settings.GcpZone}/machineTypes/{vmConfiguration.MachineType}",
            };
            if (rmTags != null)
            {
                instanceResource.Params = new InstanceParams { ResourceManagerTags = { rmTags } };
            }
            var disks = instanceTemplate.Properties.Disks;
            var disk = disks.First();
            if (disk != null)
            {
                var initializeParams = disk.InitializeParams;
                initializeParams.DiskSizeGb = vmConfiguration.HddGB;
                if (initializeParams.HasDiskType)
                {
                    initializeParams.DiskType =
                        $"projects/{settings.GcpProjectId}/zones/{settings.GcpZone}/diskTypes/"
                        + instanceTemplate.Properties.Disks[0].InitializeParams.DiskType;
                }
                initializeParams.SourceImage = instanceTemplate
                    .Properties
                    .Disks[0]
                    .InitializeParams
                    .SourceImage;
                disk.InitializeParams = initializeParams;
                instanceResource.Disks.Insert(0, disk);
            }
            var networkInterfaces = instanceTemplate.Properties.NetworkInterfaces;
            if (networkInterfaces != null)
            {
                var networkInterface = networkInterfaces.FirstOrDefault();
                if (networkInterface != null)
                {
                    networkInterface.AccessConfigs.Clear();
                    instanceResource.NetworkInterfaces.Insert(0, networkInterface);
                }
            }
            // Add the orbit environment label
            instanceResource.Labels["environment"] = settings.OrbitEnvironment;
            // Copy the labels from the instance template
            if (instanceTemplate.Properties.Labels != null)
            {
                foreach (var label in instanceTemplate.Properties.Labels)
                {
                    instanceResource.Labels.Add(label.Key, label.Value);
                }
            }
            // Add the service account
            instanceResource.ServiceAccounts.Clear();
            instanceResource.ServiceAccounts.Add(
                new ServiceAccount
                {
                    Email = settings.ServiceAccountEmail,
                    Scopes = { "https://www.googleapis.com/auth/cloud-platform" },
                }
            );
            return instanceResource;
        }
    }
}
