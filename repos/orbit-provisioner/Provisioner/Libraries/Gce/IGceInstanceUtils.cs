using System.Text.Json;
using Google.Api.Gax;
using Google.Cloud.Compute.V1;
using Grpc.Core;
using Provisioner.Models;

namespace Provisioner.Libraries.Gce
{
    public interface IGceInstanceUtils
    {
        Instance GetInstance(string instanceName);
        string GetIpAddress(string instanceName);
        Task DeleteInstance(string instanceName);
        Task CreateInstanceFromTemplate(
            string instanceName,
            string size,
            InstanceTemplate instanceTemplate
        );
        Task StopInstance(string instanceName);
        Task StartInstance(string instanceName);
    }
}
