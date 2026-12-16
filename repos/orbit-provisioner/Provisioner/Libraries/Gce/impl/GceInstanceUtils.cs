using System.Text.Json;
using Google.Cloud.Compute.V1;
using Grpc.Core;
using Provisioner.Config;
using Provisioner.Models;

namespace Provisioner.Libraries.Gce.impl
{
    public class GceInstanceUtils(
        InstancesClient client,
        ISettings settings,
        ITemplateUtils templateUtils,
        ILogger<IGceInstanceUtils> logger
    ) : IGceInstanceUtils
    {
        public Instance GetInstance(string instanceName)
        {
            logger.LogDebug("Getting instance.");
            GetInstanceRequest request = new()
            {
                Project = settings.GcpProjectId,
                Zone = settings.GcpZone,
                Instance = instanceName,
            };
            var instance = client.Get(request);
            logger.LogDebug("Received instance template.");
            return instance;
        }

        public async Task DeleteInstance(string instanceName)
        {
            logger.LogDebug("Deleting instance.");
            DeleteInstanceRequest request = new()
            {
                Project = settings.GcpProjectId,
                Zone = settings.GcpZone,
                Instance = instanceName,
            };
            var operation = client.Delete(request);
            var response = await operation.PollUntilCompletedAsync(Polling.TEN_MINUTES);
            if (response.IsFaulted)
            {
                throw new ApplicationException("Failed to delete instance.", response.Exception);
            }
            logger.LogDebug("Deleted instance.");
        }

        public string GetIpAddress(string instanceName)
        {
            logger.LogDebug("Getting instance ip address.");
            GetInstanceRequest request = new()
            {
                Project = settings.GcpProjectId,
                Zone = settings.GcpZone,
                Instance = instanceName,
            };
            var instance = client.Get(request);
            var networkInterface = instance.NetworkInterfaces.FirstOrDefault();
            if (networkInterface != null && !string.IsNullOrEmpty(networkInterface.NetworkIP))
            {
                return networkInterface.NetworkIP;
            }
            else
            {
                throw new ApplicationException("Failed to retrieve ip address from instance.");
            }
        }

        public async Task CreateInstanceFromTemplate(
            string name,
            string size,
            InstanceTemplate instanceTemplate
        )
        {
            logger.LogDebug("Creating instance from template.");
            var instanceResource = templateUtils.ConfigureInstanceResource(
                size,
                name,
                instanceTemplate
            );
            InsertInstanceRequest request = new()
            {
                Project = settings.GcpProjectId,
                Zone = settings.GcpZone,
                InstanceResource = instanceResource,
            };
            var operation = client.Insert(request);
            var response = await operation.PollUntilCompletedAsync(Polling.TEN_MINUTES);
            if (response.IsFaulted)
            {
                throw new ApplicationException(
                    "Failed to create instance from template.",
                    response.Exception
                );
            }
            logger.LogDebug("Created instance from template.");
        }

        public async Task StopInstance(string instanceName)
        {
            logger.LogDebug("Stopping instance.");
            StopInstanceRequest request = new()
            {
                Project = settings.GcpProjectId,
                Zone = settings.GcpZone,
                Instance = instanceName,
            };
            var operation = client.Stop(request);
            var response = await operation.PollUntilCompletedAsync(Polling.TEN_MINUTES);
            if (response.IsFaulted)
            {
                throw new ApplicationException("Failed to stop instance.", response.Exception);
            }
            logger.LogDebug("Stopped instance.");
        }

        public async Task StartInstance(string instanceName)
        {
            logger.LogDebug("Starting instance.");
            StartInstanceRequest request = new StartInstanceRequest
            {
                Project = settings.GcpProjectId,
                Zone = settings.GcpZone,
                Instance = instanceName,
            };
            var operation = client.Start(request);
            var response = await operation.PollUntilCompletedAsync(Polling.TEN_MINUTES);
            if (response.IsFaulted)
            {
                throw new ApplicationException("Failed to start instance.", response.Exception);
            }
            logger.LogDebug("Started instance.");
        }
    }
}
